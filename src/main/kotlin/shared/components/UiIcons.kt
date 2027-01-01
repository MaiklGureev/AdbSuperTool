package ru.gureev.shared.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

internal enum class UiGlyph {
    Add, Back, Forward, Up, Down, Refresh, Detach, Close, Export, Import, More, Visible, Delete,
    Copy, Launch, Logs, Search, ChevronDown, ChevronRight, ChevronUp,
    Folder, Link, Archive, Image, Database, File,
    Devices, Apps, Processes, Screen, Files, Logcat, Diagnostics, Console, Tools, Language, Theme,
}

@Composable
internal fun UiIcon(
    glyph: UiGlyph,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
    contentDescription: String? = null,
) {
    Canvas(
        modifier.size(UiDimensions.iconSize).then(
            if (contentDescription == null) Modifier else Modifier.semantics { this.contentDescription = contentDescription },
        ),
    ) {
        val w = size.width
        val h = size.height
        val strokeWidth = UiDimensions.iconStrokeWidth.toPx()
        val style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
            drawLine(color, Offset(w * x1, h * y1), Offset(w * x2, h * y2), strokeWidth, StrokeCap.Round)
        }
        fun rect(left: Float, top: Float, width: Float, height: Float, radius: Float = .05f) {
            drawRoundRect(color, Offset(w * left, h * top), Size(w * width, h * height), CornerRadius(w * radius), style = style)
        }
        when (glyph) {
            UiGlyph.Add -> {
                line(.5f, .18f, .5f, .82f)
                line(.18f, .5f, .82f, .5f)
            }
            UiGlyph.Back -> {
                line(.82f, .5f, .18f, .5f)
                line(.42f, .24f, .18f, .5f)
                line(.18f, .5f, .42f, .76f)
            }
            UiGlyph.Forward -> {
                line(.18f, .5f, .82f, .5f)
                line(.58f, .24f, .82f, .5f)
                line(.82f, .5f, .58f, .76f)
            }
            UiGlyph.Up -> {
                line(.5f, .82f, .5f, .18f)
                line(.24f, .42f, .5f, .18f)
                line(.5f, .18f, .76f, .42f)
            }
            UiGlyph.Down -> {
                line(.5f, .18f, .5f, .82f)
                line(.24f, .58f, .5f, .82f)
                line(.5f, .82f, .76f, .58f)
            }
            UiGlyph.Refresh -> {
                drawArc(color, 35f, 285f, false, Offset(w * .16f, h * .16f), Size(w * .68f, h * .68f), style = style)
                line(.75f, .15f, .76f, .39f)
                line(.76f, .39f, .53f, .34f)
            }
            UiGlyph.Detach -> {
                line(.42f, .16f, .84f, .16f)
                line(.84f, .16f, .84f, .58f)
                line(.84f, .16f, .46f, .54f)
                rect(.16f, .42f, .42f, .42f)
            }
            UiGlyph.Close -> {
                line(.24f, .24f, .76f, .76f)
                line(.76f, .24f, .24f, .76f)
            }
            UiGlyph.Export -> {
                line(.5f, .14f, .5f, .65f)
                line(.3f, .46f, .5f, .66f)
                line(.5f, .66f, .7f, .46f)
                line(.2f, .68f, .2f, .84f)
                line(.2f, .84f, .8f, .84f)
                line(.8f, .84f, .8f, .68f)
            }
            UiGlyph.Import -> {
                line(.5f, .66f, .5f, .14f)
                line(.3f, .34f, .5f, .14f)
                line(.5f, .14f, .7f, .34f)
                line(.2f, .68f, .2f, .84f)
                line(.2f, .84f, .8f, .84f)
                line(.8f, .84f, .8f, .68f)
            }
            UiGlyph.More -> {
                for (x in listOf(.24f, .5f, .76f)) drawCircle(color, radius = w * .055f, center = Offset(w * x, h * .5f))
            }
            UiGlyph.Visible -> {
                drawOval(color, Offset(w * .12f, h * .28f), Size(w * .76f, h * .44f), style = style)
                drawCircle(color, radius = w * .13f, center = center, style = style)
            }
            UiGlyph.Delete -> {
                line(.24f, .3f, .76f, .3f)
                line(.4f, .18f, .6f, .18f)
                line(.32f, .3f, .36f, .82f)
                line(.68f, .3f, .64f, .82f)
                line(.36f, .82f, .64f, .82f)
            }
            UiGlyph.Copy -> {
                rect(.34f, .14f, .5f, .58f)
                rect(.16f, .3f, .5f, .56f)
            }
            UiGlyph.Launch -> {
                val path = Path().apply {
                    moveTo(w * .3f, h * .18f)
                    lineTo(w * .76f, h * .5f)
                    lineTo(w * .3f, h * .82f)
                    close()
                }
                drawPath(path, color)
            }
            UiGlyph.Logs -> {
                for (y in listOf(.25f, .5f, .75f)) {
                    line(.16f, y, .28f, y)
                    line(.4f, y, .84f, y)
                }
            }
            UiGlyph.Search -> {
                drawCircle(color, radius = w * .27f, center = Offset(w * .42f, h * .42f), style = style)
                line(.62f, .62f, .82f, .82f)
            }
            UiGlyph.ChevronDown -> {
                line(.28f, .4f, .5f, .62f)
                line(.5f, .62f, .72f, .4f)
            }
            UiGlyph.ChevronRight -> {
                line(.4f, .28f, .62f, .5f)
                line(.62f, .5f, .4f, .72f)
            }
            UiGlyph.ChevronUp -> {
                line(.28f, .6f, .5f, .38f)
                line(.5f, .38f, .72f, .6f)
            }
            UiGlyph.Folder -> {
                val path = Path().apply {
                    moveTo(w * .13f, h * .27f)
                    lineTo(w * .4f, h * .27f)
                    lineTo(w * .49f, h * .38f)
                    lineTo(w * .87f, h * .38f)
                    lineTo(w * .87f, h * .78f)
                    lineTo(w * .13f, h * .78f)
                    close()
                }
                drawPath(path, color, style = style)
            }
            UiGlyph.Link -> {
                drawArc(color, 40f, 260f, false, Offset(w * .12f, h * .3f), Size(w * .48f, h * .4f), style = style)
                drawArc(color, 220f, 260f, false, Offset(w * .4f, h * .3f), Size(w * .48f, h * .4f), style = style)
                line(.36f, .5f, .64f, .5f)
            }
            UiGlyph.Archive -> {
                rect(.2f, .28f, .6f, .56f)
                rect(.16f, .16f, .68f, .16f, .02f)
                line(.42f, .5f, .58f, .5f)
            }
            UiGlyph.Image -> {
                rect(.16f, .2f, .68f, .6f)
                drawCircle(color, radius = w * .07f, center = Offset(w * .36f, h * .38f))
                line(.22f, .72f, .44f, .52f)
                line(.44f, .52f, .58f, .64f)
                line(.58f, .64f, .7f, .52f)
            }
            UiGlyph.Database -> {
                drawOval(color, Offset(w * .2f, h * .16f), Size(w * .6f, h * .26f), style = style)
                line(.2f, .29f, .2f, .71f)
                line(.8f, .29f, .8f, .71f)
                drawArc(color, 0f, 180f, false, Offset(w * .2f, h * .58f), Size(w * .6f, h * .26f), style = style)
                drawArc(color, 0f, 180f, false, Offset(w * .2f, h * .4f), Size(w * .6f, h * .26f), style = style)
            }
            UiGlyph.File -> {
                rect(.25f, .14f, .5f, .72f)
                line(.36f, .45f, .64f, .45f)
                line(.36f, .6f, .64f, .6f)
            }
            UiGlyph.Devices -> {
                val path = Path().apply {
                    moveTo(w * .5f, h * .12f)
                    lineTo(w * .88f, h * .5f)
                    lineTo(w * .5f, h * .88f)
                    lineTo(w * .12f, h * .5f)
                    close()
                }
                drawPath(path, color, style = style)
            }
            UiGlyph.Apps -> {
                rect(.16f, .16f, .29f, .29f, .04f)
                rect(.55f, .16f, .29f, .29f, .04f)
                rect(.16f, .55f, .29f, .29f, .04f)
                rect(.55f, .55f, .29f, .29f, .04f)
            }
            UiGlyph.Processes -> for (y in listOf(.27f, .5f, .73f)) line(.16f, y, .84f, y)
            UiGlyph.Screen -> {
                rect(.13f, .17f, .74f, .52f)
                line(.5f, .69f, .5f, .84f)
                line(.34f, .84f, .66f, .84f)
            }
            UiGlyph.Files -> {
                val path = Path().apply {
                    moveTo(w * .13f, h * .27f)
                    lineTo(w * .4f, h * .27f)
                    lineTo(w * .49f, h * .38f)
                    lineTo(w * .87f, h * .38f)
                    lineTo(w * .87f, h * .78f)
                    lineTo(w * .13f, h * .78f)
                    close()
                }
                drawPath(path, color, style = style)
            }
            UiGlyph.Logcat -> {
                line(.2f, .14f, .2f, .86f)
                for (y in listOf(.27f, .5f, .73f)) line(.34f, y, .84f, y)
            }
            UiGlyph.Diagnostics -> {
                drawCircle(color, radius = w * .37f, style = style)
                line(.29f, .51f, .45f, .66f)
                line(.45f, .66f, .72f, .35f)
            }
            UiGlyph.Console -> {
                line(.22f, .29f, .43f, .5f)
                line(.43f, .5f, .22f, .71f)
                line(.54f, .73f, .82f, .73f)
            }
            UiGlyph.Tools -> {
                for (y in listOf(.26f, .5f, .74f)) line(.14f, y, .86f, y)
                drawCircle(color, radius = w * .1f, center = Offset(w * .38f, h * .26f))
                drawCircle(color, radius = w * .1f, center = Offset(w * .66f, h * .5f))
                drawCircle(color, radius = w * .1f, center = Offset(w * .47f, h * .74f))
            }
            UiGlyph.Language -> {
                val radius = size.minDimension / 2 - strokeWidth
                drawCircle(color, radius = radius, style = Stroke(width = strokeWidth))
                drawOval(color, Offset(center.x - radius * .45f, center.y - radius), Size(radius * .9f, radius * 2), style = style)
                line(.14f, .5f, .86f, .5f)
            }
            UiGlyph.Theme -> {
                val radius = size.minDimension / 2 - strokeWidth
                val topLeft = Offset(center.x - radius, center.y - radius)
                val circleSize = Size(radius * 2, radius * 2)
                drawArc(color, 90f, 180f, true, topLeft, circleSize)
                drawCircle(color, radius = radius, style = style)
            }
        }
    }
}

@Composable
internal fun ButtonIcon(glyph: UiGlyph) {
    UiIcon(glyph)
    Spacer(Modifier.width(UiDimensions.buttonIconSpacing))
}
