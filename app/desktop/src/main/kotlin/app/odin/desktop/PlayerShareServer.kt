package app.odin.desktop

import app.odin.core.sharedView
import app.odin.ui.AppState
import app.odin.ui.combat.ShareHost
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.call
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.response.header
import io.ktor.server.response.respondText
import io.nayuki.qrcodegen.QrCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap

/**
 * Sirve a los celulares de la misma red los turnos y la hoja de cada PJ, solo para ver. Es aparte de [BoardServer] a propósito:
 * este sí sale de la computadora, así que no conoce el tablero, lo oculto ni ninguna orden. Apagado hasta que el DM lo prende.
 * Cada PJ tiene su llave, nueva cada vez: con la de uno no se llega a la hoja de otro.
 */
class PlayerShareServer(private val state: AppState, private val host: String = "0.0.0.0") : ShareHost {
    private val json = Json { encodeDefaults = true }
    private val keys = ConcurrentHashMap<String, String>() // ficha → llave
    private var engine: EmbeddedServer<*, *>? = null
    @Volatile private var campaignId: String? = null
    var port = 0; private set

    override val running: Boolean get() = engine != null

    override fun start(): String? {
        stop()
        val c = state.campaign ?: return "No hay una campaña abierta."
        return runCatching {
            val e = embeddedServer(CIO, host = host, port = 0) { intercept(ApplicationCallPipeline.Call) { answer(call); finish() } }.start(wait = false)
            port = runBlocking { e.engine.resolvedConnectors().first().port }
            campaignId = c.id
            engine = e
        }.exceptionOrNull()?.let { "No se pudo compartir: ${it.message}" }
    }

    override fun stop() {
        engine?.stop(100, 500)
        engine = null; campaignId = null; keys.clear()
    }

    override fun link(entryId: String, address: String): String {
        val key = keys.getOrPut(entryId) { Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(18).also { SecureRandom().nextBytes(it) }) }
        return "http://$address:$port/$key/"
    }

    override fun qr(text: String): List<BooleanArray> = QrCode.encodeText(text, QrCode.Ecc.MEDIUM).let { q -> List(q.size) { y -> BooleanArray(q.size) { x -> q.getModule(x, y) } } }

    override val addresses: List<String> get() {
        // Conectar un UDP no manda nada: solo dice por cuál dirección saldría.
        val main = runCatching { DatagramSocket().use { it.connect(InetAddress.getByName("192.0.2.1"), 9); it.localAddress.hostAddress } }.getOrNull()
        val all = runCatching {
            NetworkInterface.getNetworkInterfaces().asSequence().filter { it.isUp && !it.isLoopback }.flatMap { it.inetAddresses.asSequence() }
                .filterIsInstance<Inet4Address>().filter { !it.isLoopbackAddress && !it.isLinkLocalAddress }.map { it.hostAddress }.toList()
        }.getOrDefault(emptyList())
        return all.distinct().sortedBy { it != main }
    }

    private suspend fun answer(call: ApplicationCall) {
        call.response.header("Cache-Control", "no-store")
        call.response.header("X-Content-Type-Options", "nosniff")
        call.response.header("Referrer-Policy", "no-referrer")
        call.response.header("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; connect-src 'self'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'")
        if (call.request.httpMethod != HttpMethod.Get) return call.respondText("Solo se puede ver", status = HttpStatusCode.MethodNotAllowed)
        val parts = call.request.path().split('/')
        val entry = parts.getOrNull(1)?.let { key -> keys.entries.firstOrNull { it.value == key }?.key }
        val view = if (entry == null || parts.size != 3) null else withContext(Dispatchers.Main) { state.campaign?.takeIf { it.id == campaignId }?.sharedView(entry) }
        when {
            view == null -> call.respondText("Este enlace ya no sirve. Pídele otro código a tu DM.", status = HttpStatusCode.NotFound)
            parts[2] == "" -> call.respondText(PAGE, ContentType.Text.Html)
            parts[2] == "estado" -> call.respondText(json.encodeToString(view), ContentType.Application.Json)
            else -> call.respondText("No encontrado", status = HttpStatusCode.NotFound)
        }
    }

    private companion object {
        val PAGE: String by lazy { PlayerShareServer::class.java.getResourceAsStream("/jugador/index.html")!!.use { it.readBytes().decodeToString() } }
    }
}
