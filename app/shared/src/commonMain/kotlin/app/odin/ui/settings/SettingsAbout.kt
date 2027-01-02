package app.odin.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import app.odin.ui.AppState
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

internal const val APP_VERSION = "0.4.0-pre2"

@Composable
internal fun AboutSettings(state: AppState) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        YText("Ygdrasil · versión $APP_VERSION", style = Yg.type.heading)
        YText("Software libre bajo la licencia GPL-3.0.", style = Yg.type.body)
        YText(
            "Contenido de reglas: System Reference Document 5.1 de Wizards of the Coast, bajo CC-BY-4.0. Traducción al español de Ygdrasil.",
            style = Yg.type.body,
        )
        YText(
            "Dificultad de encuentros 5e 2014: This work includes material taken from the A5E System Reference Document (A5ESRD) by EN Publishing and available at A5ESRD.com, based on Level Up: Advanced 5th Edition, available at www.levelup5e.com. The A5ESRD is licensed under the Creative Commons Attribution 4.0 International License available at https://creativecommons.org/licenses/by/4.0/legalcode.",
            style = Yg.type.body,
        )
        YText(
            "Dificultad de encuentros 5e 2024: System Reference Document 5.2.1 (\"SRD 5.2.1\") de Wizards of the Coast LLC, disponible en https://www.dndbeyond.com/srd, bajo CC-BY-4.0 (https://creativecommons.org/licenses/by/4.0/legalcode).",
            style = Yg.type.body,
        )
        YText(
            "Tipografías Montserrat y Open Sans: SIL Open Font License 1.1. Kotlin, Compose Multiplatform, Compose Resources, Material Icons Extended, kotlinx.coroutines y kotlinx.serialization: Apache 2.0. Skia/Skiko: BSD-3-Clause y Apache 2.0.",
            style = Yg.type.body,
        )
        YText("Las texturas incluidas se generaron con FLUX.1 [schnell], bajo Apache 2.0.", style = Yg.type.body)
        YText(
            "Más detalle sobre dependencias, licencias y recursos en THIRD_PARTY.md, en el código fuente del proyecto.",
            style = Yg.type.small,
            color = Yg.c.muted,
        )
        // Lugar provisional: dónde se esconde lo decide Matsuki.
        if (!state.settings.oldKey) app.odin.ui.kit.YIconButton(androidx.compose.material.icons.Icons.Outlined.VpnKey, "Una llave vieja", onClick = {
            state.changeAppSettings(state.settings.copy(oldKey = true)); state.notify("Se guardaron una llave vieja")
        })
    }
}
