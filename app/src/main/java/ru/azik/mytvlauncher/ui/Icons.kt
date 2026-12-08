package ru.azik.mytvlauncher.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Векторные иконки лаунчера (Material-подобные, 24×24), чтобы верхняя панель
 * не зависела от эмодзи и всегда рисовалась одинаково.
 */
object LauncherIcons {

    val Mic: ImageVector by lazy {
        vector("mic") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 14f)
                curveTo(13.66f, 14f, 15f, 12.66f, 15f, 11f)
                verticalLineTo(5f)
                curveTo(15f, 3.34f, 13.66f, 2f, 12f, 2f)
                reflectiveCurveTo(9f, 3.34f, 9f, 5f)
                verticalLineTo(11f)
                curveTo(9f, 12.66f, 10.34f, 14f, 12f, 14f)
                close()
                moveTo(17f, 11f)
                curveTo(17f, 13.76f, 14.76f, 16f, 12f, 16f)
                reflectiveCurveTo(7f, 13.76f, 7f, 11f)
                horizontalLineTo(5f)
                curveTo(5f, 14.53f, 7.61f, 17.43f, 11f, 17.92f)
                verticalLineTo(21f)
                horizontalLineTo(13f)
                verticalLineTo(17.92f)
                curveTo(16.39f, 17.43f, 19f, 14.53f, 19f, 11f)
                horizontalLineTo(17f)
                close()
            }
        }
    }

    val Wifi: ImageVector by lazy {
        vector("wifi") {
            path(fill = SolidColor(Color.White)) {
                moveTo(1f, 9f)
                lineTo(3f, 11f)
                curveTo(7.97f, 6.03f, 16.03f, 6.03f, 21f, 11f)
                lineTo(23f, 9f)
                curveTo(16.93f, 2.93f, 7.07f, 2.93f, 1f, 9f)
                close()
                moveTo(9f, 17f)
                lineTo(12f, 20f)
                lineTo(15f, 17f)
                curveTo(13.35f, 15.34f, 10.65f, 15.34f, 9f, 17f)
                close()
                moveTo(5f, 13f)
                lineTo(7f, 15f)
                curveTo(9.76f, 12.24f, 14.24f, 12.24f, 17f, 15f)
                lineTo(19f, 13f)
                curveTo(15.14f, 9.14f, 8.86f, 9.14f, 5f, 13f)
                close()
            }
        }
    }

    val Gear: ImageVector by lazy {
        vector("gear") {
            path(fill = SolidColor(Color.White)) {
                moveTo(19.14f, 12.94f)
                curveTo(19.18f, 12.64f, 19.2f, 12.33f, 19.2f, 12f)
                curveTo(19.2f, 11.68f, 19.18f, 11.36f, 19.13f, 11.06f)
                lineTo(21.16f, 9.48f)
                curveTo(21.34f, 9.34f, 21.39f, 9.07f, 21.28f, 8.87f)
                lineTo(19.36f, 5.55f)
                curveTo(19.24f, 5.33f, 18.99f, 5.26f, 18.77f, 5.33f)
                lineTo(16.38f, 6.29f)
                curveTo(15.88f, 5.91f, 15.35f, 5.59f, 14.76f, 5.35f)
                lineTo(14.4f, 2.81f)
                curveTo(14.36f, 2.57f, 14.16f, 2.4f, 13.92f, 2.4f)
                lineTo(10.08f, 2.4f)
                curveTo(9.84f, 2.4f, 9.65f, 2.57f, 9.61f, 2.81f)
                lineTo(9.25f, 5.35f)
                curveTo(8.66f, 5.59f, 8.12f, 5.92f, 7.63f, 6.29f)
                lineTo(5.24f, 5.33f)
                curveTo(5.02f, 5.25f, 4.77f, 5.33f, 4.65f, 5.55f)
                lineTo(2.73f, 8.87f)
                curveTo(2.61f, 9.08f, 2.65f, 9.34f, 2.85f, 9.48f)
                lineTo(4.88f, 11.06f)
                curveTo(4.83f, 11.36f, 4.79f, 11.69f, 4.79f, 12f)
                curveTo(4.79f, 12.31f, 4.81f, 12.64f, 4.86f, 12.94f)
                lineTo(2.83f, 14.52f)
                curveTo(2.65f, 14.66f, 2.6f, 14.93f, 2.71f, 15.13f)
                lineTo(4.63f, 18.45f)
                curveTo(4.75f, 18.67f, 5f, 18.74f, 5.22f, 18.67f)
                lineTo(7.61f, 17.71f)
                curveTo(8.11f, 18.09f, 8.64f, 18.41f, 9.23f, 18.65f)
                lineTo(9.59f, 21.19f)
                curveTo(9.64f, 21.43f, 9.83f, 21.6f, 10.07f, 21.6f)
                lineTo(13.91f, 21.6f)
                curveTo(14.15f, 21.6f, 14.35f, 21.43f, 14.38f, 21.19f)
                lineTo(14.74f, 18.65f)
                curveTo(15.33f, 18.41f, 15.87f, 18.09f, 16.36f, 17.71f)
                lineTo(18.75f, 18.67f)
                curveTo(18.97f, 18.75f, 19.22f, 18.67f, 19.34f, 18.45f)
                lineTo(21.26f, 15.13f)
                curveTo(21.38f, 14.91f, 21.33f, 14.66f, 21.14f, 14.52f)
                lineTo(19.14f, 12.94f)
                close()
                moveTo(12f, 15.6f)
                curveTo(10.02f, 15.6f, 8.4f, 13.98f, 8.4f, 12f)
                reflectiveCurveTo(10.02f, 8.4f, 12f, 8.4f)
                reflectiveCurveTo(15.6f, 10.02f, 15.6f, 12f)
                reflectiveCurveTo(13.98f, 15.6f, 12f, 15.6f)
                close()
            }
        }
    }

    val Cable: ImageVector by lazy {
        vector("cable") {
            path(fill = SolidColor(Color.White)) {
                moveTo(3f, 7f)
                horizontalLineTo(21f)
                verticalLineTo(13f)
                horizontalLineTo(13f)
                verticalLineTo(17f)
                horizontalLineTo(11f)
                verticalLineTo(13f)
                horizontalLineTo(3f)
                close()
                moveTo(6f, 9f)
                horizontalLineTo(8f)
                verticalLineTo(11f)
                horizontalLineTo(6f)
                close()
                moveTo(10f, 9f)
                horizontalLineTo(12f)
                verticalLineTo(11f)
                horizontalLineTo(10f)
                close()
                moveTo(14f, 9f)
                horizontalLineTo(16f)
                verticalLineTo(11f)
                horizontalLineTo(14f)
                close()
                moveTo(18f, 9f)
                horizontalLineTo(18f)
                verticalLineTo(11f)
                horizontalLineTo(18f)
                close()
            }
        }
    }

    val Cast: ImageVector by lazy {
        vector("cast") {
            path(fill = SolidColor(Color.White)) {
                moveTo(1f, 18f)
                verticalLineTo(21f)
                horizontalLineTo(4f)
                curveTo(4f, 19.34f, 2.66f, 18f, 1f, 18f)
                close()
                moveTo(1f, 14f)
                verticalLineTo(16f)
                curveTo(3.76f, 16f, 6f, 18.24f, 6f, 21f)
                horizontalLineTo(8f)
                curveTo(8f, 17.13f, 4.87f, 14f, 1f, 14f)
                close()
                moveTo(1f, 10f)
                verticalLineTo(12f)
                curveTo(5.97f, 12f, 10f, 16.03f, 10f, 21f)
                horizontalLineTo(12f)
                curveTo(12f, 14.92f, 7.07f, 10f, 1f, 10f)
                close()
                moveTo(21f, 3f)
                horizontalLineTo(3f)
                curveTo(1.9f, 3f, 1f, 3.9f, 1f, 5f)
                verticalLineTo(8f)
                horizontalLineTo(3f)
                verticalLineTo(5f)
                horizontalLineTo(21f)
                verticalLineTo(19f)
                horizontalLineTo(14f)
                verticalLineTo(21f)
                horizontalLineTo(21f)
                curveTo(22.1f, 21f, 23f, 20.1f, 23f, 19f)
                verticalLineTo(5f)
                curveTo(23f, 3.9f, 22.1f, 3f, 21f, 3f)
                close()
            }
        }
    }

    val Grid: ImageVector by lazy {
        vector("grid") {
            path(fill = SolidColor(Color.White)) {
                moveTo(3f, 3f)
                horizontalLineTo(10f)
                verticalLineTo(10f)
                horizontalLineTo(3f)
                close()
                moveTo(14f, 3f)
                horizontalLineTo(21f)
                verticalLineTo(10f)
                horizontalLineTo(14f)
                close()
                moveTo(3f, 14f)
                horizontalLineTo(10f)
                verticalLineTo(21f)
                horizontalLineTo(3f)
                close()
                moveTo(14f, 14f)
                horizontalLineTo(21f)
                verticalLineTo(21f)
                horizontalLineTo(14f)
                close()
            }
        }
    }

    /** Кнопка выключения: разомкнутое кольцо и вертикальный шток. */
    val Power: ImageVector by lazy {
        vector("power") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 2.8f)
                lineTo(12f, 11.4f)
                moveTo(7.4f, 5.9f)
                arcTo(6.6f, 6.6f, 0f, true, false, 16.6f, 5.9f)
            }
        }
    }

    /** Кнопка перезагрузки: классический круговой рефреш — кольцо с разрывом и стрелкой. */
    val Reboot: ImageVector by lazy {
        vector("reboot") {
            // Замкнутая залитая фигура (Material «refresh»): кольцо с разрывом
            // и наконечником-стрелкой. Заливка рендерится ровно при любом размере.
            path(fill = SolidColor(Color.White)) {
                moveTo(17.65f, 6.35f)
                curveTo(16.2f, 4.9f, 14.21f, 4f, 12f, 4f)
                curveTo(7.58f, 4f, 4.01f, 7.58f, 4.01f, 12f)
                curveTo(4.01f, 16.42f, 7.58f, 20f, 12f, 20f)
                curveTo(15.73f, 20f, 18.84f, 17.45f, 19.73f, 14f)
                horizontalLineTo(17.65f)
                curveTo(16.83f, 16.33f, 14.61f, 18f, 12f, 18f)
                curveTo(8.69f, 18f, 6f, 15.31f, 6f, 12f)
                curveTo(6f, 8.69f, 8.69f, 6f, 12f, 6f)
                curveTo(13.66f, 6f, 15.14f, 6.69f, 16.22f, 7.78f)
                lineTo(13f, 11f)
                horizontalLineTo(20f)
                verticalLineTo(4f)
                close()
            }
        }
    }

    val Newspaper: ImageVector by lazy {
        vector("newspaper") {
            // Страница газеты с «вырезанными» строками (EvenOdd) и загнутым краем.
            path(
                fill = SolidColor(Color.White),
                pathFillType = androidx.compose.ui.graphics.PathFillType.EvenOdd,
            ) {
                moveTo(4f, 4f)
                horizontalLineTo(17f)
                verticalLineTo(20f)
                horizontalLineTo(4f)
                close()
                moveTo(6.5f, 7.5f)
                horizontalLineTo(14.5f)
                verticalLineTo(9f)
                horizontalLineTo(6.5f)
                close()
                moveTo(6.5f, 10.8f)
                horizontalLineTo(14.5f)
                verticalLineTo(12.3f)
                horizontalLineTo(6.5f)
                close()
                moveTo(6.5f, 14.1f)
                horizontalLineTo(11.5f)
                verticalLineTo(15.6f)
                horizontalLineTo(6.5f)
                close()
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(17.5f, 6.5f)
                horizontalLineTo(20f)
                verticalLineTo(17.5f)
                curveTo(20f, 18.88f, 18.88f, 20f, 17.5f, 20f)
                horizontalLineTo(16f)
                verticalLineTo(6.5f)
                close()
            }
        }
    }

    private fun vector(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()
}
