package com.lofifireplace.mobile.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Лёгкий набор векторных иконок Material (вместо тяжёлого material-icons-extended). */
object AppIcons {
    val Pause: ImageVector by lazy {
        ImageVector.Builder("Pause", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(6f, 19f); horizontalLineToRelative(4f); verticalLineTo(5f); horizontalLineTo(6f); close()
                moveTo(14f, 5f); verticalLineToRelative(14f); horizontalLineToRelative(4f); verticalLineTo(5f); close()
            }
        }.build()
    }

    val SkipPrevious: ImageVector by lazy {
        ImageVector.Builder("SkipPrevious", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(6f, 6f); horizontalLineToRelative(2f); verticalLineToRelative(12f); horizontalLineTo(6f); close()
                moveTo(9.5f, 12f); lineToRelative(8.5f, 6f); verticalLineTo(6f); close()
            }
        }.build()
    }

    val SkipNext: ImageVector by lazy {
        ImageVector.Builder("SkipNext", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(6f, 18f); lineToRelative(8.5f, -6f); lineTo(6f, 6f); close()
                moveTo(16f, 6f); verticalLineToRelative(12f); horizontalLineToRelative(2f); verticalLineTo(6f); close()
            }
        }.build()
    }

    val Rewind10: ImageVector by lazy {
        ImageVector.Builder("Rewind10", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(11f, 18f); verticalLineTo(6f); lineToRelative(-8.5f, 6f); close()
                moveTo(11.5f, 12f); lineToRelative(8.5f, 6f); verticalLineTo(6f); close()
            }
        }.build()
    }

    val Forward10: ImageVector by lazy {
        ImageVector.Builder("Forward10", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(4f, 18f); lineToRelative(8.5f, -6f); lineTo(4f, 6f); close()
                moveTo(13f, 6f); verticalLineToRelative(12f); lineToRelative(8.5f, -6f); close()
            }
        }.build()
    }

    val Replay: ImageVector by lazy {
        ImageVector.Builder("Replay", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 5f); verticalLineTo(1f); lineTo(7f, 6f); lineToRelative(5f, 5f); verticalLineTo(7f)
                curveToRelative(3.31f, 0f, 6f, 2.69f, 6f, 6f); reflectiveCurveToRelative(-2.69f, 6f, -6f, 6f)
                reflectiveCurveToRelative(-6f, -2.69f, -6f, -6f); horizontalLineTo(4f)
                curveToRelative(0f, 4.42f, 3.58f, 8f, 8f, 8f); reflectiveCurveToRelative(8f, -3.58f, 8f, -8f)
                reflectiveCurveToRelative(-3.58f, -8f, -8f, -8f); close()
            }
        }.build()
    }

    val Bedtime: ImageVector by lazy {
        ImageVector.Builder("Bedtime", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(12.34f, 2.02f)
                curveTo(6.59f, 1.82f, 2f, 6.42f, 2f, 12f)
                curveToRelative(0f, 5.52f, 4.48f, 10f, 10f, 10f)
                curveToRelative(3.71f, 0f, 6.93f, -2.02f, 8.66f, -5.02f)
                curveToRelative(-7.51f, -0.25f, -12.09f, -8.43f, -8.32f, -14.96f); close()
            }
        }.build()
    }

    val Link: ImageVector by lazy {
        ImageVector.Builder("Link", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(3.9f, 12f); curveToRelative(0f, -1.71f, 1.39f, -3.1f, 3.1f, -3.1f)
                horizontalLineToRelative(4f); verticalLineTo(7f); horizontalLineTo(7f)
                curveToRelative(-2.76f, 0f, -5f, 2.24f, -5f, 5f); reflectiveCurveToRelative(2.24f, 5f, 5f, 5f)
                horizontalLineToRelative(4f); verticalLineToRelative(-1.9f); horizontalLineTo(7f)
                curveToRelative(-1.71f, 0f, -3.1f, -1.39f, -3.1f, -3.1f); close()
                moveTo(8f, 13f); horizontalLineToRelative(8f); verticalLineToRelative(-2f); horizontalLineTo(8f); close()
                moveTo(17f, 7f); horizontalLineToRelative(-4f); verticalLineToRelative(1.9f); horizontalLineToRelative(4f)
                curveToRelative(1.71f, 0f, 3.1f, 1.39f, 3.1f, 3.1f); reflectiveCurveToRelative(-1.39f, 3.1f, -3.1f, 3.1f)
                horizontalLineToRelative(-4f); verticalLineTo(17f); horizontalLineToRelative(4f)
                curveToRelative(2.76f, 0f, 5f, -2.24f, 5f, -5f); reflectiveCurveToRelative(-2.24f, -5f, -5f, -5f); close()
            }
        }.build()
    }

    val OpenExternal: ImageVector by lazy {
        ImageVector.Builder("OpenExternal", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(19f, 19f); horizontalLineTo(5f); verticalLineTo(5f); horizontalLineToRelative(7f); verticalLineTo(3f); horizontalLineTo(5f)
                curveToRelative(-1.11f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(14f)
                curveToRelative(0f, 1.1f, 0.89f, 2f, 2f, 2f); horizontalLineToRelative(14f)
                curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineToRelative(-7f); horizontalLineToRelative(-2f); verticalLineToRelative(7f); close()
                moveTo(14f, 3f); verticalLineToRelative(2f); horizontalLineToRelative(3.59f); lineToRelative(-9.83f, 9.83f)
                lineToRelative(1.41f, 1.41f); lineTo(19f, 6.41f); verticalLineTo(10f); horizontalLineToRelative(2f); verticalLineTo(3f); close()
            }
        }.build()
    }

    val Tune: ImageVector by lazy {
        ImageVector.Builder("Tune", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(3f, 17f); verticalLineToRelative(2f); horizontalLineToRelative(6f); verticalLineToRelative(-2f); horizontalLineTo(3f); close()
                moveTo(3f, 5f); verticalLineToRelative(2f); horizontalLineToRelative(10f); verticalLineTo(5f); horizontalLineTo(3f); close()
                moveTo(13f, 21f); verticalLineToRelative(-2f); horizontalLineToRelative(8f); verticalLineToRelative(-2f); horizontalLineToRelative(-8f); verticalLineToRelative(-2f); horizontalLineToRelative(-2f); verticalLineToRelative(6f); close()
                moveTo(7f, 9f); verticalLineToRelative(2f); horizontalLineTo(3f); verticalLineToRelative(2f); horizontalLineToRelative(4f); verticalLineToRelative(2f); horizontalLineToRelative(2f); verticalLineTo(9f); close()
                moveTo(21f, 13f); verticalLineToRelative(-2f); horizontalLineTo(11f); verticalLineToRelative(2f); close()
                moveTo(15f, 9f); horizontalLineToRelative(2f); verticalLineTo(7f); horizontalLineToRelative(4f); verticalLineTo(5f); horizontalLineToRelative(-4f); verticalLineTo(3f); horizontalLineToRelative(-2f); close()
            }
        }.build()
    }

    val VolumeUp: ImageVector by lazy {
        ImageVector.Builder("VolumeUp", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(3f, 9f); verticalLineToRelative(6f); horizontalLineToRelative(4f); lineToRelative(5f, 5f); verticalLineTo(4f); lineTo(7f, 9f); close()
                moveTo(16.5f, 12f); curveToRelative(0f, -1.77f, -1.02f, -3.29f, -2.5f, -4.03f); verticalLineToRelative(8.05f)
                curveToRelative(1.48f, -0.73f, 2.5f, -2.25f, 2.5f, -4.02f); close()
                moveTo(14f, 3.23f); verticalLineToRelative(2.06f); curveToRelative(2.89f, 0.86f, 5f, 3.54f, 5f, 6.71f)
                reflectiveCurveToRelative(-2.11f, 5.85f, -5f, 6.71f); verticalLineToRelative(2.06f)
                curveToRelative(4.01f, -0.91f, 7f, -4.49f, 7f, -8.77f); reflectiveCurveToRelative(-2.99f, -7.86f, -7f, -8.77f); close()
            }
        }.build()
    }

    val Flame: ImageVector by lazy {
        ImageVector.Builder("Flame", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(13.5f, 0.67f); curveToRelative(0f, 0f, 0.74f, 2.65f, 0.74f, 4.8f)
                curveToRelative(0f, 2.06f, -1.35f, 3.73f, -3.41f, 3.73f)
                curveToRelative(-2.07f, 0f, -3.63f, -1.67f, -3.63f, -3.73f)
                lineToRelative(0.03f, -0.36f); curveTo(5.21f, 7.51f, 4f, 10.62f, 4f, 14f)
                curveToRelative(0f, 4.42f, 3.58f, 8f, 8f, 8f); reflectiveCurveToRelative(8f, -3.58f, 8f, -8f)
                curveTo(20f, 8.61f, 17.41f, 3.8f, 13.5f, 0.67f); close()
            }
        }.build()
    }

    val QueueMusic: ImageVector by lazy {
        ImageVector.Builder("QueueMusic", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(15f, 6f); horizontalLineTo(3f); verticalLineToRelative(2f); horizontalLineToRelative(12f); close()
                moveTo(15f, 10f); horizontalLineTo(3f); verticalLineToRelative(2f); horizontalLineToRelative(12f); close()
                moveTo(3f, 16f); horizontalLineToRelative(8f); verticalLineToRelative(-2f); horizontalLineTo(3f); close()
                moveTo(17f, 6f); verticalLineToRelative(8.18f); curveToRelative(-0.31f, -0.11f, -0.65f, -0.18f, -1f, -0.18f)
                curveToRelative(-1.66f, 0f, -3f, 1.34f, -3f, 3f); reflectiveCurveToRelative(1.34f, 3f, 3f, 3f)
                reflectiveCurveToRelative(3f, -1.34f, 3f, -3f); verticalLineTo(8f); horizontalLineToRelative(3f); verticalLineTo(6f); close()
            }
        }.build()
    }

    val PlaylistAdd: ImageVector by lazy {
        ImageVector.Builder("PlaylistAdd", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(14f, 10f); horizontalLineTo(3f); verticalLineToRelative(2f); horizontalLineToRelative(11f); close()
                moveTo(14f, 6f); horizontalLineTo(3f); verticalLineToRelative(2f); horizontalLineToRelative(11f); close()
                moveTo(18f, 14f); verticalLineToRelative(-4f); horizontalLineToRelative(-2f); verticalLineToRelative(4f)
                horizontalLineToRelative(-4f); verticalLineToRelative(2f); horizontalLineToRelative(4f); verticalLineToRelative(4f)
                horizontalLineToRelative(2f); verticalLineToRelative(-4f); horizontalLineToRelative(4f); verticalLineToRelative(-2f); close()
                moveTo(3f, 16f); horizontalLineToRelative(7f); verticalLineToRelative(-2f); horizontalLineTo(3f); close()
            }
        }.build()
    }

    val ClearSweep: ImageVector by lazy {
        ImageVector.Builder("ClearSweep", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(15f, 16f); horizontalLineToRelative(4f); verticalLineToRelative(2f); horizontalLineToRelative(-4f); close()
                moveTo(15f, 8f); horizontalLineToRelative(7f); verticalLineToRelative(2f); horizontalLineToRelative(-7f); close()
                moveTo(15f, 12f); horizontalLineToRelative(6f); verticalLineToRelative(2f); horizontalLineToRelative(-6f); close()
                moveTo(3f, 18f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(6f)
                curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(8f); horizontalLineTo(3f); close()
                moveTo(14f, 5f); horizontalLineToRelative(-3f); lineToRelative(-1f, -1f); horizontalLineTo(6f); lineTo(5f, 5f)
                horizontalLineTo(2f); verticalLineToRelative(2f); horizontalLineToRelative(12f); close()
            }
        }.build()
    }
}
