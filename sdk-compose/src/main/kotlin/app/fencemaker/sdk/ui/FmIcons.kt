package app.fencemaker.sdk.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Stroke icons (24x24 viewBox, 1.6 stroke by default). */
object FmIcons {
    private fun icon(name: String, strokeWidth: Float = 1.6f, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { d ->
                addPath(
                    pathData = addPathNodes(d),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = strokeWidth,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    val Pin = icon("pin", 1.6f, "M12 21s7-6.1 7-11.5A7 7 0 0 0 5 9.5C5 14.9 12 21 12 21Z", "M14.3 9.5a2.3 2.3 0 1 1-4.6 0a2.3 2.3 0 0 1 4.6 0Z")
    val Battery = icon("battery", 1.6f, "M4 7h14a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2Z", "M22 10v4", "M12 9l-3 4h3l-1 3 3-4h-2l0-3")
    val Bell = icon("bell", 1.6f, "M6 10a6 6 0 1 1 12 0c0 4 1.5 5.5 1.5 5.5H4.5S6 14 6 10Z", "M10 18a2 2 0 0 0 4 0")
    val Check = icon("check", 2.6f, "M5 13l4 4L19 7")
    val Warn = icon("warn", 1.6f, "M12 3L2 20h20L12 3Z", "M12 10v4", "M12 17h.01")
    val Building = icon("building", 1.6f, "M4 21V5a1 1 0 0 1 1-1h7a1 1 0 0 1 1 1v16", "M13 10h5a1 1 0 0 1 1 1v10", "M7 8h2M7 12h2M7 16h2M16 14h2M16 18h2")
    val ChevronRight = icon("chevron-right", 1.8f, "M9 18l6-6-6-6")
    val ChevronLeft = icon("chevron-left", 1.8f, "M15 18l-6-6 6-6")
    val Gear = icon(
        "gear", 1.4f,
        "M15 12a3 3 0 1 1-6 0a3 3 0 0 1 6 0Z",
        "M19.4 13a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V19a2 2 0 1 1-4 0v-.09a1.65 1.65 0 0 0-1.08-1.51 1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H4a2 2 0 1 1 0-4h.09A1.65 1.65 0 0 0 5.6 9.09a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H10a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9c.14.6.63 1.05 1.25 1.15.25.04.5.07.75.07H21a2 2 0 1 1 0 4h-.09c-.6 0-1.15.4-1.51 1Z",
    )
}
