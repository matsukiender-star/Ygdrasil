package app.odin.ui

import app.odin.core.CampaignOps
import app.odin.core.Entry
import app.odin.core.nowMillis
import app.odin.core.api.ApiLog
import app.odin.core.api.ApiResult
import app.odin.core.api.CampaignApi
import app.odin.core.api.Source

/** Aplica una operación de [CampaignApi] con el historial de deshacer de la app y la anota en [ApiLog] (fuente APP). */
fun AppState.api(key: String? = null, op: (app.odin.core.Campaign, Long) -> ApiResult) = update(key) { c ->
    val now = nowMillis()
    when (val r = op(c, now)) {
        is ApiResult.Ok -> { ApiLog.record(Source.APP, r.changes, now); r.campaign }
        is ApiResult.Fail -> throw IllegalArgumentException(r.message)
    }
}

/** Guarda una ficha por la API. Sin nombre (mientras se escribe) se guarda como antes, sin pasar por la API. */
fun AppState.upsert(e: Entry, key: String? = null) =
    if (e.name.isBlank()) update(key) { CampaignOps.upsertEntry(it, e, nowMillis()) }
    else api(key) { c, now -> CampaignApi.upsertEntry(c, e, now) }

fun AppState.deleteEntries(ids: List<String>) = api { c, now ->
    ids.fold(ApiResult.Ok(c, emptyList()) as ApiResult) { acc, id ->
        if (acc !is ApiResult.Ok) acc
        else when (val r = CampaignApi.deleteEntry(acc.campaign, id, now)) {
            is ApiResult.Ok -> ApiResult.Ok(r.campaign, acc.changes + r.changes)
            else -> r
        }
    }
}
