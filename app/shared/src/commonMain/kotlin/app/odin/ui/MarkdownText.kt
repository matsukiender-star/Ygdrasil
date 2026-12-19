package app.odin.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.odin.core.MarkdownLite
import app.odin.core.Mentions
import app.odin.ui.kit.LocalMentionCampaign
import app.odin.core.MdBlock
import app.odin.core.Span
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

/** Muestra texto con formato ligero (títulos, negritas, cursivas y viñetas) usando [MarkdownLite]. */
@Composable
internal fun MarkdownText(text: String, modifier: Modifier = Modifier) {
    val colors = Yg.c
    val campaign = LocalMentionCampaign.current
    val blocks = remember(text, campaign) { MarkdownLite.blocks(campaign?.let { Mentions.display(text, it) } ?: text) }
    if (blocks.isEmpty()) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> YText(
                    block.text,
                    style = if (block.level <= 2) Yg.type.title else Yg.type.heading,
                    color = colors.text,
                    modifier = Modifier.padding(top = 4.dp),
                )
                is MdBlock.Paragraph -> BasicText(
                    text = buildSpans(block.spans),
                    style = Yg.type.body.copy(color = colors.text),
                )
                is MdBlock.Bullet -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    YText("•", style = Yg.type.body, color = colors.accent)
                    BasicText(
                        text = buildSpans(block.spans),
                        style = Yg.type.body.copy(color = colors.text),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

private fun buildSpans(spans: List<Span>): AnnotatedString = buildAnnotatedString {
    spans.forEach { s ->
        val style = SpanStyle(
            fontWeight = if (s.bold) FontWeight.Bold else null,
            fontStyle = if (s.italic) FontStyle.Italic else null,
        )
        withStyle(style) { append(s.text) }
    }
}
