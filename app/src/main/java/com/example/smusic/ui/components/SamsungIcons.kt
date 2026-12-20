package com.example.smusic.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Hand-authored One UI vector icons matching Samsung Music 16.2.46.0 pixel proportions.
 */
object SamsungIcons {

    private val White = SolidColor(Color.White)

    /** Solid softly-rounded right-pointing play triangle, optically centered. */
    val Play: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungPlay",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = White,
                stroke = White,
                strokeLineWidth = 1.6f,
                strokeLineJoin = StrokeJoin.Round,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(8.0f, 5.8f)
                lineTo(18.2f, 12.0f)
                lineTo(8.0f, 18.2f)
                close()
            }
        }.build()
    }

    /** Two slim rounded vertical pill bars matching Samsung Music's pause button. */
    val Pause: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungPause",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Left bar: x 6.9..10.3, y 5.2..18.8, r=1.5
            path(fill = White) {
                moveTo(8.4f, 5.2f)
                lineTo(8.8f, 5.2f)
                arcTo(1.5f, 1.5f, 0f, false, true, 10.3f, 6.7f)
                lineTo(10.3f, 17.3f)
                arcTo(1.5f, 1.5f, 0f, false, true, 8.8f, 18.8f)
                lineTo(8.4f, 18.8f)
                arcTo(1.5f, 1.5f, 0f, false, true, 6.9f, 17.3f)
                lineTo(6.9f, 6.7f)
                arcTo(1.5f, 1.5f, 0f, false, true, 8.4f, 5.2f)
                close()
            }
            // Right bar: x 13.7..17.1, y 5.2..18.8, r=1.5
            path(fill = White) {
                moveTo(15.2f, 5.2f)
                lineTo(15.6f, 5.2f)
                arcTo(1.5f, 1.5f, 0f, false, true, 17.1f, 6.7f)
                lineTo(17.1f, 17.3f)
                arcTo(1.5f, 1.5f, 0f, false, true, 15.6f, 18.8f)
                lineTo(15.2f, 18.8f)
                arcTo(1.5f, 1.5f, 0f, false, true, 13.7f, 17.3f)
                lineTo(13.7f, 6.7f)
                arcTo(1.5f, 1.5f, 0f, false, true, 15.2f, 5.2f)
                close()
            }
        }.build()
    }

    /** Double left-pointing triangles with vertical bar (|◀◀). */
    val Previous: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungPrevious",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Left vertical bar
            path(
                fill = White,
                stroke = White,
                strokeLineWidth = 0.6f,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.6f, 6.8f)
                lineTo(5.8f, 6.8f)
                lineTo(5.8f, 17.2f)
                lineTo(4.6f, 17.2f)
                close()
            }
            // Inner triangle pointing left
            path(
                fill = White,
                stroke = White,
                strokeLineWidth = 0.9f,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.4f, 12.0f)
                lineTo(12.6f, 7.2f)
                lineTo(12.6f, 16.8f)
                close()
            }
            // Outer triangle pointing left
            path(
                fill = White,
                stroke = White,
                strokeLineWidth = 0.9f,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(13.1f, 12.0f)
                lineTo(19.3f, 7.2f)
                lineTo(19.3f, 16.8f)
                close()
            }
        }.build()
    }

    /** Double right-pointing triangles with vertical bar (▶▶|). */
    val Next: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungNext",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Outer left triangle pointing right
            path(
                fill = White,
                stroke = White,
                strokeLineWidth = 0.9f,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(10.9f, 12.0f)
                lineTo(4.7f, 7.2f)
                lineTo(4.7f, 16.8f)
                close()
            }
            // Inner triangle pointing right
            path(
                fill = White,
                stroke = White,
                strokeLineWidth = 0.9f,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(17.6f, 12.0f)
                lineTo(11.4f, 7.2f)
                lineTo(11.4f, 16.8f)
                close()
            }
            // Right vertical bar
            path(
                fill = White,
                stroke = White,
                strokeLineWidth = 0.6f,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(18.2f, 6.8f)
                lineTo(19.4f, 6.8f)
                lineTo(19.4f, 17.2f)
                lineTo(18.2f, 17.2f)
                close()
            }
        }.build()
    }

    /** Thin crossing S-curves with right chevrons (Shuffle ON). */
    val ShuffleOn: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungShuffleOn",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Lower-left to upper-right curve
            path(
                stroke = White,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.6f, 16.2f)
                lineTo(6.6f, 16.2f)
                curveTo(10.4f, 16.2f, 11.4f, 7.8f, 15.2f, 7.8f)
                lineTo(19.9f, 7.8f)
            }
            // Upper-left to lower-right curve
            path(
                stroke = White,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.6f, 7.8f)
                lineTo(6.6f, 7.8f)
                curveTo(10.4f, 7.8f, 11.4f, 16.2f, 15.2f, 16.2f)
                lineTo(19.9f, 16.2f)
            }
            // Top-right chevron
            path(
                stroke = White,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(17.7f, 5.4f)
                lineTo(20.2f, 7.8f)
                lineTo(17.7f, 10.2f)
            }
            // Bottom-right chevron
            path(
                stroke = White,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(17.7f, 13.8f)
                lineTo(20.2f, 16.2f)
                lineTo(17.7f, 18.6f)
            }
        }.build()
    }

    /** Thin crossing S-curves with diagonal strikethrough slash (Shuffle OFF). */
    val ShuffleOff: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungShuffleOff",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = White,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.6f, 16.2f)
                lineTo(6.6f, 16.2f)
                curveTo(10.4f, 16.2f, 11.4f, 7.8f, 15.2f, 7.8f)
                lineTo(19.9f, 7.8f)
            }
            path(
                stroke = White,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.6f, 7.8f)
                lineTo(6.6f, 7.8f)
                curveTo(10.4f, 7.8f, 11.4f, 16.2f, 15.2f, 16.2f)
                lineTo(19.9f, 16.2f)
            }
            path(
                stroke = White,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(17.7f, 5.4f)
                lineTo(20.2f, 7.8f)
                lineTo(17.7f, 10.2f)
            }
            path(
                stroke = White,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(17.7f, 13.8f)
                lineTo(20.2f, 16.2f)
                lineTo(17.7f, 18.6f)
            }
            // Diagonal slash across crossing point
            path(
                stroke = White,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(6.2f, 4.4f)
                lineTo(18.0f, 19.6f)
            }
        }.build()
    }

    /** Capital 'A' above a horizontal rightward arrow (Repeat OFF — Play all once). */
    val RepeatOff: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungRepeatOff",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Capital A
            path(
                stroke = White,
                strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(8.8f, 12.6f)
                lineTo(11.6f, 5.8f)
                lineTo(14.4f, 12.6f)
                moveTo(9.7f, 10.6f)
                lineTo(13.5f, 10.6f)
            }
            // Horizontal arrow below A
            path(
                stroke = White,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.6f, 15.8f)
                lineTo(18.9f, 15.8f)
                moveTo(16.6f, 13.5f)
                lineTo(19.2f, 15.8f)
                lineTo(16.6f, 18.1f)
            }
        }.build()
    }

    /** Rounded rectangular arrow loop with capital 'A' centered (Repeat ALL). */
    val RepeatAll: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungRepeatAll",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Top loop arrow (left-up-right)
            path(
                stroke = White,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.9f, 12.1f)
                lineTo(4.9f, 10.0f)
                curveTo(4.9f, 8.2f, 6.2f, 7.0f, 8.0f, 7.0f)
                lineTo(18.6f, 7.0f)
                moveTo(16.4f, 4.7f)
                lineTo(19.0f, 7.0f)
                lineTo(16.4f, 9.3f)
            }
            // Bottom loop arrow (right-down-left)
            path(
                stroke = White,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(19.1f, 11.9f)
                lineTo(19.1f, 14.0f)
                curveTo(19.1f, 15.8f, 17.8f, 17.0f, 16.0f, 17.0f)
                lineTo(5.4f, 17.0f)
                moveTo(7.6f, 14.7f)
                lineTo(5.0f, 17.0f)
                lineTo(7.6f, 19.3f)
            }
            // Centered small 'A'
            path(
                stroke = White,
                strokeLineWidth = 1.35f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(10.0f, 14.3f)
                lineTo(12.0f, 9.6f)
                lineTo(14.0f, 14.3f)
                moveTo(10.6f, 12.8f)
                lineTo(13.4f, 12.8f)
            }
        }.build()
    }

    /** Rounded rectangular arrow loop with '1' centered (Repeat ONE). */
    val RepeatOne: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungRepeatOne",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = White,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.9f, 12.1f)
                lineTo(4.9f, 10.0f)
                curveTo(4.9f, 8.2f, 6.2f, 7.0f, 8.0f, 7.0f)
                lineTo(18.6f, 7.0f)
                moveTo(16.4f, 4.7f)
                lineTo(19.0f, 7.0f)
                lineTo(16.4f, 9.3f)
            }
            path(
                stroke = White,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(19.1f, 11.9f)
                lineTo(19.1f, 14.0f)
                curveTo(19.1f, 15.8f, 17.8f, 17.0f, 16.0f, 17.0f)
                lineTo(5.4f, 17.0f)
                moveTo(7.6f, 14.7f)
                lineTo(5.0f, 17.0f)
                lineTo(7.6f, 19.3f)
            }
            // Centered small '1'
            path(
                stroke = White,
                strokeLineWidth = 1.45f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(10.8f, 10.8f)
                lineTo(12.3f, 9.6f)
                lineTo(12.3f, 14.3f)
            }
        }.build()
    }

    /** Three horizontal rounded bars + tucked eighth-note on bottom-right (≡♪). */
    val Queue: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungQueue",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = White,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
            ) {
                // Top full bar
                moveTo(4.0f, 7.0f)
                lineTo(18.6f, 7.0f)
                // Middle bar
                moveTo(4.0f, 11.6f)
                lineTo(13.0f, 11.6f)
                // Bottom shorter bar
                moveTo(4.0f, 16.2f)
                lineTo(10.4f, 16.2f)
            }
            // Note stem + curved flag
            path(
                stroke = White,
                strokeLineWidth = 1.55f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(16.6f, 16.4f)
                lineTo(16.6f, 10.4f)
                lineTo(19.6f, 11.4f)
                curveTo(20.1f, 11.6f, 20.2f, 12.6f, 19.6f, 13.4f)
            }
            // Filled oval notehead
            path(fill = White, pathFillType = PathFillType.NonZero) {
                moveTo(17.1f, 16.8f)
                curveTo(17.1f, 18.0f, 15.8f, 19.0f, 14.2f, 19.0f)
                curveTo(12.8f, 19.0f, 12.1f, 18.1f, 12.3f, 16.9f)
                curveTo(12.5f, 15.7f, 13.8f, 14.8f, 15.2f, 14.8f)
                curveTo(16.3f, 14.8f, 17.1f, 15.6f, 17.1f, 16.8f)
                close()
            }
        }.build()
    }

    /** Samsung One UI Sort icon: downward left-barbed half-arrow + 3 decreasing horizontal bars. */
    val Sort: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungSort",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = White,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Left vertical downward half-arrow
                moveTo(6.2f, 5.2f)
                lineTo(6.2f, 18.8f)
                lineTo(3.6f, 16.0f)
                // Three decreasing bars aligned left
                moveTo(10.0f, 6.6f)
                lineTo(20.2f, 6.6f)
                moveTo(10.0f, 12.0f)
                lineTo(17.2f, 12.0f)
                moveTo(10.0f, 17.4f)
                lineTo(14.0f, 17.4f)
            }
        }.build()
    }

    /** Delicate thin One UI heart outline (~1.75dp stroke). */
    val HeartOutline: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungHeartOutline",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = White,
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12.0f, 19.6f)
                curveTo(11.6f, 19.6f, 11.2f, 19.4f, 10.9f, 19.1f)
                curveTo(6.4f, 15.3f, 3.8f, 12.8f, 3.8f, 9.2f)
                curveTo(3.8f, 6.5f, 5.9f, 4.5f, 8.4f, 4.5f)
                curveTo(9.9f, 4.5f, 11.2f, 5.2f, 12.0f, 6.4f)
                curveTo(12.8f, 5.2f, 14.1f, 4.5f, 15.6f, 4.5f)
                curveTo(18.1f, 4.5f, 20.2f, 6.5f, 20.2f, 9.2f)
                curveTo(20.2f, 12.8f, 17.6f, 15.3f, 13.1f, 19.1f)
                curveTo(12.8f, 19.4f, 12.4f, 19.6f, 12.0f, 19.6f)
                close()
            }
        }.build()
    }

    /** Softly-rounded filled One UI heart matching [HeartOutline] silhouette. */
    val HeartFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungHeartFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = White,
                stroke = White,
                strokeLineWidth = 0.6f,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12.0f, 19.6f)
                curveTo(11.6f, 19.6f, 11.2f, 19.4f, 10.9f, 19.1f)
                curveTo(6.4f, 15.3f, 3.8f, 12.8f, 3.8f, 9.2f)
                curveTo(3.8f, 6.5f, 5.9f, 4.5f, 8.4f, 4.5f)
                curveTo(9.9f, 4.5f, 11.2f, 5.2f, 12.0f, 6.4f)
                curveTo(12.8f, 5.2f, 14.1f, 4.5f, 15.6f, 4.5f)
                curveTo(18.1f, 4.5f, 20.2f, 6.5f, 20.2f, 9.2f)
                curveTo(20.2f, 12.8f, 17.6f, 15.3f, 13.1f, 19.1f)
                curveTo(12.8f, 19.4f, 12.4f, 19.6f, 12.0f, 19.6f)
                close()
            }
        }.build()
    }

    /** Wide thin One UI downward collapse chevron (∨). */
    val ChevronDown: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungChevronDown",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = White,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5.6f, 9.0f)
                lineTo(12.0f, 15.4f)
                lineTo(18.4f, 9.0f)
            }
        }.build()
    }

    /** Thin One UI left chevron used as Back button in detail screens (‹). */
    val Back: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungBack",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = White,
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(15.2f, 5.2f)
                lineTo(8.4f, 12.0f)
                lineTo(15.2f, 18.8f)
            }
        }.build()
    }

    /** Outlined One UI speaker with two curved sound wave arcs. */
    val VolumeOn: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungVolumeOn",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Speaker cone body
            path(
                stroke = White,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.8f, 9.4f)
                lineTo(7.4f, 9.4f)
                lineTo(12.4f, 5.4f)
                lineTo(12.4f, 18.6f)
                lineTo(7.4f, 14.6f)
                lineTo(3.8f, 14.6f)
                close()
            }
            // Inner wave arc
            path(
                stroke = White,
                strokeLineWidth = 1.55f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(15.6f, 8.8f)
                curveTo(17.1f, 10.6f, 17.1f, 13.4f, 15.6f, 15.2f)
            }
            // Outer wave arc
            path(
                stroke = White,
                strokeLineWidth = 1.55f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(18.2f, 6.2f)
                curveTo(21.0f, 9.4f, 21.0f, 14.6f, 18.2f, 17.8f)
            }
        }.build()
    }

    /** Outlined One UI speaker with diagonal mute slash (no wave arcs). */
    val VolumeOff: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungVolumeOff",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = White,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5.2f, 9.4f)
                lineTo(8.8f, 9.4f)
                lineTo(13.8f, 5.4f)
                lineTo(13.8f, 18.6f)
                lineTo(8.8f, 14.6f)
                lineTo(5.2f, 14.6f)
                close()
            }
            // Diagonal slash across cone
            path(
                stroke = White,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(5.6f, 5.4f)
                lineTo(17.6f, 18.4f)
            }
        }.build()
    }

    /** Slimmer crisp 3 vertical dots matching One UI toolbars and track rows. */
    val MoreVert: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungMoreVert",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            val r = 1.35f
            listOf(6.2f, 12.0f, 17.8f).forEach { cy ->
                path(fill = White) {
                    moveTo(12.0f, cy - r)
                    arcTo(r, r, 0f, false, true, 12.0f, cy + r)
                    arcTo(r, r, 0f, false, true, 12.0f, cy - r)
                    close()
                }
            }
        }.build()
    }

    /** Clean thin One UI outlined folder icon for folder thumbnail corner badges. */
    val FolderOutline: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungFolderOutline",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = White,
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.4f, 6.8f)
                curveTo(3.4f, 5.7f, 4.3f, 4.8f, 5.4f, 4.8f)
                lineTo(9.2f, 4.8f)
                lineTo(11.3f, 7.2f)
                lineTo(18.6f, 7.2f)
                curveTo(19.7f, 7.2f, 20.6f, 8.1f, 20.6f, 9.2f)
                lineTo(20.6f, 17.2f)
                curveTo(20.6f, 18.3f, 19.7f, 19.2f, 18.6f, 19.2f)
                lineTo(5.4f, 19.2f)
                curveTo(4.3f, 19.2f, 3.4f, 18.3f, 3.4f, 17.2f)
                close()
            }
        }.build()
    }

    /** Thin One UI checkmark for Sort dropdown menus. */
    val Check: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungCheck",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = White,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5.2f, 12.6f)
                lineTo(9.8f, 17.2f)
                lineTo(19.0f, 7.6f)
            }
        }.build()
    }

    /** Thin One UI close cross (×) for Queue item removal. */
    val Close: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungClose",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = White,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(6.6f, 6.6f)
                lineTo(17.4f, 17.4f)
                moveTo(17.4f, 6.6f)
                lineTo(6.6f, 17.4f)
            }
        }.build()
    }

    /** Clean One UI eighth-note placeholder icon when a track has no album art. */
    val MusicNote: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungMusicNote",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = White,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12.2f, 16.0f)
                lineTo(12.2f, 4.8f)
                lineTo(17.4f, 6.4f)
                curveTo(18.0f, 6.6f, 18.2f, 7.4f, 17.8f, 8.4f)
                lineTo(17.2f, 9.6f)
            }
            path(fill = White) {
                moveTo(12.8f, 16.4f)
                curveTo(12.8f, 18.2f, 10.9f, 19.6f, 8.8f, 19.6f)
                curveTo(6.9f, 19.6f, 5.8f, 18.4f, 6.1f, 16.7f)
                curveTo(6.4f, 15.0f, 8.2f, 13.7f, 10.2f, 13.7f)
                curveTo(11.8f, 13.7f, 12.8f, 14.8f, 12.8f, 16.4f)
                close()
            }
        }.build()
    }

    /** Thin One UI plus (+) icon matching Samsung Music toolbars and Now Playing action row. */
    val Plus: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungPlus",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = White,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12.0f, 5.2f)
                lineTo(12.0f, 18.8f)
                moveTo(5.2f, 12.0f)
                lineTo(18.8f, 12.0f)
            }
        }.build()
    }

    /** Thin One UI pencil icon matching Samsung Music Queue Edit mode button. */
    val Edit: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungEdit",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = White,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.8f, 19.2f)
                lineTo(5.8f, 15.2f)
                lineTo(16.0f, 5.0f)
                curveTo(16.6f, 4.4f, 17.6f, 4.4f, 18.2f, 5.0f)
                lineTo(19.0f, 5.8f)
                curveTo(19.6f, 6.4f, 19.6f, 7.4f, 19.0f, 8.0f)
                lineTo(8.8f, 18.2f)
                close()
                moveTo(14.3f, 6.7f)
                lineTo(17.3f, 9.7f)
            }
        }.build()
    }

    /** Crisp 2-bar drag handle (≡) for reordering items in Queue edit mode. */
    val DragHandle: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungDragHandle",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = White,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(5.4f, 9.2f)
                lineTo(18.6f, 9.2f)
                moveTo(5.4f, 14.8f)
                lineTo(18.6f, 14.8f)
            }
        }.build()
    }

    /** Thin One UI trash can icon for Delete actions. */
    val Trash: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungTrash",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = White,
                strokeLineWidth = 1.55f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.6f, 7.0f)
                lineTo(19.4f, 7.0f)
                moveTo(9.2f, 7.0f)
                lineTo(9.2f, 5.2f)
                curveTo(9.2f, 4.6f, 9.7f, 4.2f, 10.3f, 4.2f)
                lineTo(13.7f, 4.2f)
                curveTo(14.3f, 4.2f, 14.8f, 4.6f, 14.8f, 5.2f)
                lineTo(14.8f, 7.0f)
                moveTo(6.6f, 7.0f)
                lineTo(7.4f, 18.4f)
                curveTo(7.5f, 19.2f, 8.1f, 19.8f, 8.9f, 19.8f)
                lineTo(15.1f, 19.8f)
                curveTo(15.9f, 19.8f, 16.5f, 19.2f, 16.6f, 18.4f)
                lineTo(17.4f, 7.0f)
                moveTo(10.2f, 10.6f)
                lineTo(10.2f, 16.4f)
                moveTo(13.8f, 10.6f)
                lineTo(13.8f, 16.4f)
            }
        }.build()
    }

    /** Thin One UI circled minus (⊖) Remove icon from Samsung Music Queue Edit toolbar. */
    val RemoveCircle: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungRemoveCircle",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = White,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12.0f, 3.6f)
                arcTo(8.4f, 8.4f, 0f, false, true, 12.0f, 20.4f)
                arcTo(8.4f, 8.4f, 0f, false, true, 12.0f, 3.6f)
                close()
                moveTo(7.9f, 12.0f)
                lineTo(16.1f, 12.0f)
            }
        }.build()
    }

    /** Stacked up-down chevrons (⌃⌄) matching Samsung Music Queue Edit reorder handle. */
    val ReorderChevrons: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungReorderChevrons",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = White,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Up chevron
                moveTo(7.6f, 9.6f)
                lineTo(12.0f, 5.4f)
                lineTo(16.4f, 9.6f)
                // Down chevron
                moveTo(7.6f, 14.4f)
                lineTo(12.0f, 18.6f)
                lineTo(16.4f, 14.4f)
            }
        }.build()
    }

    /** Samsung One UI scroll-to-top icon: short top bar above a crisp upward chevron. */
    val ScrollToTop: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungScrollToTop",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = White,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Short top bar
                moveTo(7.0f, 7.2f)
                lineTo(17.0f, 7.2f)
                // Upward chevron
                moveTo(7.0f, 15.6f)
                lineTo(12.0f, 10.8f)
                lineTo(17.0f, 15.6f)
            }
        }.build()
    }

    /** Samsung One UI magnifying glass search icon. */
    val Search: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungSearch",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = White,
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Circle lens
                moveTo(10.6f, 4.0f)
                arcTo(6.6f, 6.6f, 0f, false, true, 10.6f, 17.2f)
                arcTo(6.6f, 6.6f, 0f, false, true, 10.6f, 4.0f)
                close()
                // Handle
                moveTo(15.4f, 15.4f)
                lineTo(19.9f, 19.9f)
            }
        }.build()
    }

    /** Samsung Music 16.2.46.0 Now Playing top-bar Equalizer / SoundAlive icon (5 vertical bars). */
    /**
     * Exact Samsung Music 16.2.46.0 Now Playing 5-bar equalizer icon
     * (measured from SM-A307FN: heights 16 / 26 / 20 / 9 / 14 px, flat baseline).
     */
    val Equalizer: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungEqualizer",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Bars: (xCenter, topY) — bottom baseline at y = 19.6f, bar width = 1.6f
            val bars = listOf(
                3.6f to 10.4f,  // h = 9.2 (16px)
                7.8f to 4.6f,   // h = 15.0 (26px - tallest)
                12.0f to 8.1f,  // h = 11.5 (20px)
                16.2f to 14.4f, // h = 5.2 (9px - shortest)
                20.4f to 11.5f, // h = 8.1 (14px)
            )
            val halfW = 0.78f
            val bottom = 19.6f
            bars.forEach { (cx, top) ->
                path(fill = White) {
                    moveTo(cx - halfW, top)
                    lineTo(cx + halfW, top)
                    lineTo(cx + halfW, bottom)
                    lineTo(cx - halfW, bottom)
                    close()
                }
            }
        }.build()
    }

    /**
     * Globe with small magnifying glass matching Samsung Music Track Details top bar.
     */
    val WebSearch: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungWebSearch",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = White,
                strokeLineWidth = 1.55f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Outer globe circle (cut at bottom-right by magnifier)
                moveTo(11.5f, 20.5f)
                arcTo(8.5f, 8.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 20.0f, 12.0f)
                // Latitude lines
                moveTo(3.6f, 9.0f); lineTo(19.4f, 9.0f)
                moveTo(3.6f, 14.5f); lineTo(12.2f, 14.5f)
                // Meridian curves
                moveTo(11.5f, 3.5f)
                curveTo(8.5f, 6.2f, 7.6f, 10.0f, 7.6f, 12.0f)
                curveTo(7.6f, 14.5f, 8.6f, 17.8f, 11.5f, 20.5f)
                moveTo(11.5f, 3.5f)
                curveTo(14.3f, 6.0f, 15.2f, 9.0f, 15.4f, 11.5f)
                // Small magnifying glass at bottom-right
                moveTo(19.3f, 16.4f)
                arcTo(2.9f, 2.9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 13.5f, 16.4f)
                arcTo(2.9f, 2.9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 19.3f, 16.4f)
                moveTo(18.6f, 18.6f); lineTo(21.2f, 21.2f)
            }
        }.build()
    }

    /**
     * Connected 3-node share icon matching Samsung Music Edit mode bottom bar.
     */
    val Share: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungShare",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = White,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Connecting lines
                moveTo(8.5f, 10.7f); lineTo(15.5f, 6.8f)
                moveTo(8.5f, 13.3f); lineTo(15.5f, 17.2f)
                // Left node
                moveTo(8.6f, 12.0f)
                arcTo(2.4f, 2.4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 3.8f, 12.0f)
                arcTo(2.4f, 2.4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 8.6f, 12.0f)
                // Top-right node
                moveTo(20.2f, 5.5f)
                arcTo(2.4f, 2.4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 15.4f, 5.5f)
                arcTo(2.4f, 2.4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 20.2f, 5.5f)
                // Bottom-right node
                moveTo(20.2f, 18.5f)
                arcTo(2.4f, 2.4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 15.4f, 18.5f)
                arcTo(2.4f, 2.4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 20.2f, 18.5f)
            }
        }.build()
    }

    /**
     * Circular Smart View icon (two curved chasing arrows with small center play triangle)
     * matching Samsung Music 16.2.46.0 Now Playing top bar.
     */
    val SmartView: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungSmartView",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = White,
                strokeLineWidth = 1.55f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Top-left to right arc
                moveTo(4.6f, 10.6f)
                arcTo(7.6f, 7.6f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18.3f, 7.6f)
                // Arrowhead on top-right
                moveTo(15.6f, 7.9f)
                lineTo(18.5f, 7.8f)
                lineTo(18.1f, 4.9f)
                // Bottom-right to left arc
                moveTo(19.4f, 13.4f)
                arcTo(7.6f, 7.6f, 0f, isMoreThanHalf = false, isPositiveArc = true, 5.7f, 16.4f)
                // Arrowhead on bottom-left
                moveTo(8.4f, 16.1f)
                lineTo(5.5f, 16.2f)
                lineTo(5.9f, 19.1f)
                // Inner play triangle
                moveTo(10.3f, 9.4f)
                lineTo(15.0f, 12.0f)
                lineTo(10.3f, 14.6f)
                close()
            }
        }.build()
    }
}
