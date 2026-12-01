package com.invatech.pockit.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.invatech.pockit.R

/** A responsive snow cap and evergreen garland used by cards throughout the app. */
@Composable
fun BoxScope.ChristmasCardDecor(modifier: Modifier = Modifier) {
    if (!LocalFestivalTheme.current.isChristmas) return
    Canvas(
        modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .height(38.dp)
    ) {
        val w = size.width
        val snow = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, size.height * .25f)
            cubicTo(w * .88f, size.height * .52f, w * .77f, size.height * .17f, w * .64f, size.height * .42f)
            cubicTo(w * .49f, size.height * .70f, w * .38f, size.height * .24f, w * .23f, size.height * .47f)
            cubicTo(w * .13f, size.height * .62f, w * .07f, size.height * .34f, 0f, size.height * .55f)
            close()
        }
        drawPath(snow, Color.White.copy(alpha = .96f))
        drawPath(snow, Color(0xFFD8E9E3).copy(alpha = .72f), style = Stroke(1.dp.toPx()))

        // Tiny Santa cap: static vector decoration, so it is virtually free on scrolling cards.
        val cap = Path().apply {
            moveTo(w * .035f, size.height * .43f)
            quadraticTo(w * .09f, -size.height * .12f, w * .16f, size.height * .45f)
            close()
        }
        drawPath(cap, Color(0xFFC6283D))
        drawRoundRect(
            Color.White,
            topLeft = Offset(w * .025f, size.height * .36f),
            size = androidx.compose.ui.geometry.Size(w * .145f, 7.dp.toPx()),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx())
        )
        drawCircle(Color.White, 4.4.dp.toPx(), Offset(w * .10f, size.height * .04f))

        // Wrapped gift tucked into the snow edge.
        val giftLeft = w * .53f
        drawRoundRect(
            Color(0xFFC6283D),
            topLeft = Offset(giftLeft, size.height * .14f),
            size = androidx.compose.ui.geometry.Size(18.dp.toPx(), 15.dp.toPx()),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx())
        )
        drawRect(Color(0xFFF1C453), Offset(giftLeft + 7.dp.toPx(), size.height * .14f), androidx.compose.ui.geometry.Size(4.dp.toPx(), 15.dp.toPx()))
        drawRect(Color(0xFFF1C453), Offset(giftLeft, size.height * .25f), androidx.compose.ui.geometry.Size(18.dp.toPx(), 3.dp.toPx()))
        drawCircle(Color(0xFFF1C453), 3.dp.toPx(), Offset(giftLeft + 7.dp.toPx(), size.height * .10f))
        drawCircle(Color(0xFFF1C453), 3.dp.toPx(), Offset(giftLeft + 12.dp.toPx(), size.height * .10f))

        val branchY = size.height * .18f
        drawLine(Color(0xFF165E43), Offset(w * .66f, branchY), Offset(w * .98f, branchY * .52f), 3.dp.toPx(), StrokeCap.Round)
        repeat(7) { index ->
            val x = w * (.69f + index * .043f)
            drawLine(Color(0xFF237553), Offset(x, branchY), Offset(x - 11.dp.toPx(), branchY - 9.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
            drawLine(Color(0xFF237553), Offset(x, branchY), Offset(x - 8.dp.toPx(), branchY + 10.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
        }
        listOf(.78f, .84f, .90f).forEachIndexed { index, x ->
            drawCircle(Color(0xFFC4233A), 4.2.dp.toPx(), Offset(w * x, branchY + if (index == 1) 5.dp.toPx() else 0f))
            drawCircle(Color.White.copy(alpha = .55f), 1.1.dp.toPx(), Offset(w * x - 1.dp.toPx(), branchY - 1.dp.toPx()))
        }

        // Pair of Christmas bells beneath the evergreen sprig.
        listOf(.92f, .955f).forEachIndexed { index, x ->
            val bellY = size.height * (.34f + index * .05f)
            drawCircle(Color(0xFFE2B33D), 5.3.dp.toPx(), Offset(w * x, bellY))
            drawLine(Color(0xFF9D6D16), Offset(w * x - 5.dp.toPx(), bellY + 4.dp.toPx()), Offset(w * x + 5.dp.toPx(), bellY + 4.dp.toPx()), 1.5.dp.toPx(), StrokeCap.Round)
            drawCircle(Color(0xFF8F5A16), 1.7.dp.toPx(), Offset(w * x, bellY + 6.dp.toPx()))
        }
    }
}

/** Generated winter landscape; intended as a decorative edge, never as content. */
@Composable
fun ChristmasLandscapeStrip(modifier: Modifier = Modifier) {
    if (!LocalFestivalTheme.current.isChristmas) return
    Image(
        painter = painterResource(R.drawable.pockit_christmas_snow_strip),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
    )
}

/** A shallow snow shelf for navigation bars that keeps icons and labels unobstructed. */
@Composable
fun BoxScope.ChristmasNavigationDecor(modifier: Modifier = Modifier) {
    if (!LocalFestivalTheme.current.isChristmas) return
    Canvas(
        modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .height(18.dp)
    ) {
        val snow = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width, size.height * .34f)
            cubicTo(size.width * .78f, size.height, size.width * .63f, size.height * .22f, size.width * .45f, size.height * .62f)
            cubicTo(size.width * .28f, size.height, size.width * .13f, size.height * .26f, 0f, size.height * .58f)
            close()
        }
        drawPath(snow, Color.White.copy(alpha = .98f))
        drawPath(snow, Color(0xFFD7E8E1), style = Stroke(1.dp.toPx()))

        // Small gift anchors the navigation snow without covering any destination.
        val giftX = size.width * .48f
        drawRoundRect(
            Color(0xFFB3263E),
            Offset(giftX, 1.dp.toPx()),
            androidx.compose.ui.geometry.Size(18.dp.toPx(), 12.dp.toPx()),
            androidx.compose.ui.geometry.CornerRadius(2.dp.toPx())
        )
        drawRect(Color(0xFFF2C14E), Offset(giftX + 7.dp.toPx(), 1.dp.toPx()), androidx.compose.ui.geometry.Size(4.dp.toPx(), 12.dp.toPx()))
    }
}
