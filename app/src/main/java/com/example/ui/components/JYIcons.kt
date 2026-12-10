package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * JY Music icon set, drawn from scratch on a 24dp grid.
 *
 * Rules: 24dp box, 1.9dp stroke, round caps and round joins, 2dp safe margin.
 * The vectors are black; [androidx.compose.material3.Icon] tints them, so the
 * same icon works white, grey or accent green.
 */
object JYIcons {

    private const val STROKE = 1.9f

    private fun build(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(block).build()

    /** Line icon: stroke only. */
    private fun ImageVector.Builder.line(block: PathBuilder.() -> Unit) = path(
        fill = null,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = STROKE,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = block
    )

    /** Thicker line, for bars and dots. */
    private fun ImageVector.Builder.stroke(width: Float, block: PathBuilder.() -> Unit) = path(
        fill = null,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = width,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = block
    )

    /** Filled shape. Stroking it too rounds the corners. */
    private fun ImageVector.Builder.shape(block: PathBuilder.() -> Unit) = path(
        fill = SolidColor(Color.Black),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.4f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = block
    )

    /** Filled shape with no stroke. */
    private fun ImageVector.Builder.solid(block: PathBuilder.() -> Unit) = path(
        fill = SolidColor(Color.Black),
        pathBuilder = block
    )

    /** Circle from four cubic curves, so no arc maths is needed. */
    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        val k = r * 0.5523f
        moveTo(cx, cy - r)
        curveTo(cx + k, cy - r, cx + r, cy - k, cx + r, cy)
        curveTo(cx + r, cy + k, cx + k, cy + r, cx, cy + r)
        curveTo(cx - k, cy + r, cx - r, cy + k, cx - r, cy)
        curveTo(cx - r, cy - k, cx - k, cy - r, cx, cy - r)
        close()
    }

    // ---------------------------------------------------------------- playback

    val Play: ImageVector = build("jy_play") {
        shape {
            moveTo(8f, 5.2f)
            lineTo(19f, 12f)
            lineTo(8f, 18.8f)
            close()
        }
    }

    val Pause: ImageVector = build("jy_pause") {
        stroke(3.2f) {
            moveTo(8.5f, 5.6f)
            lineTo(8.5f, 18.4f)
            moveTo(15.5f, 5.6f)
            lineTo(15.5f, 18.4f)
        }
    }

    val Next: ImageVector = build("jy_next") {
        shape {
            moveTo(7.6f, 5.2f)
            lineTo(16.6f, 12f)
            lineTo(7.6f, 18.8f)
            close()
        }
        stroke(2.6f) {
            moveTo(19f, 5.4f)
            lineTo(19f, 18.6f)
        }
    }

    val Previous: ImageVector = build("jy_previous") {
        shape {
            moveTo(16.4f, 5.2f)
            lineTo(7.4f, 12f)
            lineTo(16.4f, 18.8f)
            close()
        }
        stroke(2.6f) {
            moveTo(5f, 5.4f)
            lineTo(5f, 18.6f)
        }
    }

    val Shuffle: ImageVector = build("jy_shuffle") {
        line {
            moveTo(3.5f, 7.5f)
            lineTo(6.4f, 7.5f)
            curveTo(8.1f, 7.5f, 9.0f, 8.3f, 10.0f, 9.8f)
            lineTo(14.0f, 14.2f)
            curveTo(15.0f, 15.7f, 15.9f, 16.5f, 17.6f, 16.5f)
            lineTo(20.5f, 16.5f)
            moveTo(3.5f, 16.5f)
            lineTo(6.4f, 16.5f)
            curveTo(8.1f, 16.5f, 9.0f, 15.7f, 10.0f, 14.2f)
            lineTo(14.0f, 9.8f)
            curveTo(15.0f, 8.3f, 15.9f, 7.5f, 17.6f, 7.5f)
            lineTo(20.5f, 7.5f)
        }
        line {
            moveTo(18.2f, 5.2f)
            lineTo(20.5f, 7.5f)
            lineTo(18.2f, 9.8f)
        }
        line {
            moveTo(18.2f, 14.2f)
            lineTo(20.5f, 16.5f)
            lineTo(18.2f, 18.8f)
        }
    }

    val Repeat: ImageVector = build("jy_repeat") {
        line {
            moveTo(6.6f, 4.8f)
            lineTo(15.8f, 4.8f)
            curveTo(17.7f, 4.8f, 19.2f, 6.3f, 19.2f, 8.2f)
            lineTo(19.2f, 10.4f)
            moveTo(17.4f, 19.2f)
            lineTo(8.2f, 19.2f)
            curveTo(6.3f, 19.2f, 4.8f, 17.7f, 4.8f, 15.8f)
            lineTo(4.8f, 13.6f)
        }
        line {
            moveTo(16.9f, 8.1f)
            lineTo(19.2f, 10.4f)
            lineTo(21.5f, 8.1f)
            moveTo(2.5f, 15.9f)
            lineTo(4.8f, 13.6f)
            lineTo(7.1f, 15.9f)
        }
    }

    val RepeatOne: ImageVector = build("jy_repeat_one") {
        line {
            moveTo(6.6f, 4.8f)
            lineTo(15.8f, 4.8f)
            curveTo(17.7f, 4.8f, 19.2f, 6.3f, 19.2f, 8.2f)
            lineTo(19.2f, 10.4f)
            moveTo(17.4f, 19.2f)
            lineTo(8.2f, 19.2f)
            curveTo(6.3f, 19.2f, 4.8f, 17.7f, 4.8f, 15.8f)
            lineTo(4.8f, 13.6f)
        }
        line {
            moveTo(16.9f, 8.1f)
            lineTo(19.2f, 10.4f)
            lineTo(21.5f, 8.1f)
            moveTo(2.5f, 15.9f)
            lineTo(4.8f, 13.6f)
            lineTo(7.1f, 15.9f)
        }
        stroke(1.7f) {
            moveTo(10.8f, 10.4f)
            lineTo(12.1f, 9.4f)
            lineTo(12.1f, 15.4f)
        }
    }

    // ------------------------------------------------------------------ chrome

    val ChevronDown: ImageVector = build("jy_chevron_down") {
        line {
            moveTo(6f, 9.5f)
            lineTo(12f, 15.5f)
            lineTo(18f, 9.5f)
        }
    }

    val More: ImageVector = build("jy_more") {
        solid { circle(5.6f, 12f, 1.7f) }
        solid { circle(12f, 12f, 1.7f) }
        solid { circle(18.4f, 12f, 1.7f) }
    }

    val Plus: ImageVector = build("jy_plus") {
        line {
            moveTo(12f, 5.5f)
            lineTo(12f, 18.5f)
            moveTo(5.5f, 12f)
            lineTo(18.5f, 12f)
        }
    }

    val Heart: ImageVector = build("jy_heart") {
        line {
            moveTo(12f, 20f)
            curveTo(12f, 20f, 3.6f, 15.3f, 3.6f, 9.7f)
            curveTo(3.6f, 6.9f, 5.8f, 4.7f, 8.5f, 4.7f)
            curveTo(10.2f, 4.7f, 11.4f, 5.6f, 12f, 6.5f)
            curveTo(12.6f, 5.6f, 13.8f, 4.7f, 15.5f, 4.7f)
            curveTo(18.2f, 4.7f, 20.4f, 6.9f, 20.4f, 9.7f)
            curveTo(20.4f, 15.3f, 12f, 20f, 12f, 20f)
            close()
        }
    }

    val HeartFilled: ImageVector = build("jy_heart_filled") {
        solid {
            moveTo(12f, 20f)
            curveTo(12f, 20f, 3.6f, 15.3f, 3.6f, 9.7f)
            curveTo(3.6f, 6.9f, 5.8f, 4.7f, 8.5f, 4.7f)
            curveTo(10.2f, 4.7f, 11.4f, 5.6f, 12f, 6.5f)
            curveTo(12.6f, 5.6f, 13.8f, 4.7f, 15.5f, 4.7f)
            curveTo(18.2f, 4.7f, 20.4f, 6.9f, 20.4f, 9.7f)
            curveTo(20.4f, 15.3f, 12f, 20f, 12f, 20f)
            close()
        }
    }

    // ------------------------------------------------------------ quick actions

    val Queue: ImageVector = build("jy_queue") {
        line {
            moveTo(4f, 6.5f)
            lineTo(15f, 6.5f)
            moveTo(4f, 12f)
            lineTo(15f, 12f)
            moveTo(4f, 17.5f)
            lineTo(11f, 17.5f)
        }
        shape {
            moveTo(16.6f, 14.4f)
            lineTo(21f, 17.2f)
            lineTo(16.6f, 20f)
            close()
        }
    }

    val Lyrics: ImageVector = build("jy_lyrics") {
        line {
            moveTo(8.5f, 4.5f)
            lineTo(15.5f, 4.5f)
            curveTo(18.4f, 4.5f, 20.5f, 6.6f, 20.5f, 9.5f)
            lineTo(20.5f, 12.5f)
            curveTo(20.5f, 15.4f, 18.4f, 17.5f, 15.5f, 17.5f)
            lineTo(11.5f, 17.5f)
            lineTo(8f, 20.4f)
            lineTo(8f, 17.5f)
            lineTo(8.5f, 17.5f)
            curveTo(5.6f, 17.5f, 3.5f, 15.4f, 3.5f, 12.5f)
            lineTo(3.5f, 9.5f)
            curveTo(3.5f, 6.6f, 5.6f, 4.5f, 8.5f, 4.5f)
            close()
        }
        stroke(1.6f) {
            moveTo(8f, 9.5f)
            lineTo(16f, 9.5f)
            moveTo(8f, 12.8f)
            lineTo(13.4f, 12.8f)
        }
    }

    val Speed: ImageVector = build("jy_speed") {
        line {
            moveTo(3.6f, 15.4f)
            curveTo(3.6f, 10.8f, 7.4f, 7f, 12f, 7f)
            curveTo(16.6f, 7f, 20.4f, 10.8f, 20.4f, 15.4f)
        }
        stroke(2f) {
            moveTo(12f, 15.6f)
            lineTo(16.2f, 10.9f)
        }
        solid { circle(12f, 15.6f, 1.6f) }
    }

    val Timer: ImageVector = build("jy_timer") {
        line {
            circle(12f, 12.6f, 7.6f)
        }
        stroke(1.9f) {
            moveTo(12f, 8.6f)
            lineTo(12f, 12.6f)
            lineTo(15.4f, 14.4f)
        }
        stroke(2f) {
            moveTo(9.6f, 2.6f)
            lineTo(14.4f, 2.6f)
        }
    }

    val Equalizer: ImageVector = build("jy_equalizer") {
        stroke(1.6f) {
            moveTo(7f, 4.6f)
            lineTo(7f, 19.4f)
            moveTo(12f, 4.6f)
            lineTo(12f, 19.4f)
            moveTo(17f, 4.6f)
            lineTo(17f, 19.4f)
        }
        solid { circle(7f, 9.4f, 2.6f) }
        solid { circle(12f, 14.8f, 2.6f) }
        solid { circle(17f, 7.8f, 2.6f) }
    }

    /** Placeholder when a track has no embedded artwork. */
    val MusicNote: ImageVector = build("jy_music_note") {
        stroke(1.9f) {
            moveTo(10.4f, 17.2f)
            lineTo(10.4f, 5.6f)
            lineTo(18.2f, 4.2f)
            lineTo(18.2f, 15.4f)
        }
        solid { circle(8.2f, 17.4f, 2.3f) }
        solid { circle(16f, 15.6f, 2.3f) }
    }
}
