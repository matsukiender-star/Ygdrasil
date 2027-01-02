package app.odin.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.*
import app.odin.ui.kit.*
import app.odin.ui.tools.ToolButtons

/** Comprarle o venderle a una tienda: el precio se cobra con las monedas de la campaña y se da el cambio. */
@Composable
internal fun ShopDialog(state: AppState, c: Campaign, shop: Entry, close: () -> Unit) {
    val customers = c.entries.filter { it.id != shop.id && !it.archived && it.category.hasInventory && it.category != Category.SHOP }.sortedBy { it.category != Category.PLAYER }
    var who by remember { mutableStateOf(customers.firstOrNull()?.id) }
    var selling by remember { mutableStateOf(false) }
    var percent by remember(selling) { mutableStateOf(if (selling) 50 else 100) }
    val cart = remember(who, selling) { mutableStateMapOf<String, Int>() }
    val customer = customers.firstOrNull { it.id == who }
    val from = if (selling) customer else shop
    val payer = if (selling) shop else customer
    val total = from?.let { ShopSale.total(c, it, cart, percent) } ?: 0
    val known = Money.coins(c).isNotEmpty()
    val enough = selling || customer != null && Money.worth(c, customer.inventory) >= total
    YDialog(shop.name, close, maxWidth = 640.dp, actions = {
        YButton("Cerrar", close)
        YButton(if (selling) "Vender" else "Comprar", {
            if (from != null && payer != null) {
                val before = state.campaign
                state.update { ShopSale.sell(it, from.id, payer.id, cart.toMap(), percent, selling, nowMillis()) }
                if (state.campaign !== before) { state.notify(if (selling) "${shop.name} pagó ${Money.text(c, total)}" else "${payer.name} pagó ${Money.text(c, total)}"); cart.clear() }
            }
        }, kind = YButtonKind.FILLED, enabled = known && enough && customer != null && cart.values.any { it > 0 })
    }) {
        if (customer == null) return@YDialog YText("Falta un personaje que compre.", color = Yg.c.muted)
        ToolButtons {
            YPicker("Cliente", customer.name, customers, { it.name }, { who = it.id })
            YPicker("Qué hace", if (selling) "Le vende a la tienda" else "Compra", listOf(false, true), { if (it) "Le vende a la tienda" else "Compra" }, { selling = it })
            YPicker("Regateo", "$percent % del precio", listOf(25, 50, 75, 80, 90, 100, 110, 125, 150, 200), { "$it %" }, { percent = it })
        }
        if (!known) YText("Las monedas de esta campaña no son oro, plata o cobre, así que no se puede calcular el cambio. Usa Intercambiar.", color = Yg.c.danger)
        val items = from?.inventory?.items.orEmpty().filter { it.quantity > 0 }
        if (items.isEmpty()) YText(if (selling) "${customer.name} no lleva nada que vender." else "No hay mercancía. Agrégala en el inventario de la tienda.", color = Yg.c.muted)
        items.forEach { item ->
            val price = ShopSale.unitPrice(c, item, percent)
            val n = cart[item.id] ?: 0
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    YText(item.label(c) + if (item.profile?.tags?.contains("secreto") == true) " (secreto)" else "")
                    YText((if (price == null) "Sin precio: sale en 0" else Money.text(c, Money.payable(c, price))) + " · hay ${item.quantity}", style = Yg.type.small, color = Yg.c.muted)
                }
                if (n > 0) YIconButton(Icons.Outlined.Remove, "Uno menos de ${item.label(c)}", { cart[item.id] = n - 1 })
                YText("$n", Modifier.widthIn(min = 20.dp), style = Yg.type.heading)
                if (n < item.quantity) YIconButton(Icons.Outlined.Add, "Uno más de ${item.label(c)}", { cart[item.id] = n + 1 })
            }
        }
        YDivider()
        YText("Total: ${Money.text(c, total)}", style = Yg.type.heading, color = if (enough) Yg.c.text else Yg.c.danger)
        if (!selling) YText("${customer.name} lleva ${Money.text(c, Money.worth(c, customer.inventory))}" + if (enough) "" else ": no alcanza.", style = Yg.type.small, color = if (enough) Yg.c.muted else Yg.c.danger)
    }
}
