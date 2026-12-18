package com.aryan.reader

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** The RanobeDB logo (logo.svg) as a vector; use it with tint = Color.Unspecified to keep its colours. */
internal val RanobeLogo: ImageVector by lazy {
    ImageVector.Builder("RanobeLogo", 24.dp, 24.dp, 48f, 48f).apply {
        fun shape(color: Long, vararg points: Pair<Float, Float>) = path(fill = SolidColor(Color(color))) {
            moveTo(points[0].first, points[0].second)
            points.drop(1).forEach { lineTo(it.first, it.second) }
            close()
        }
        shape(0xFF73739C, 0f to 4f, 8f to 4f, 8f to 44f, 0f to 44f)
        shape(0xFFBBBCCE, 9f to 4f, 17f to 4f, 27f to 44f, 19f to 44f)
        shape(0xFF696987, 20f to 4f, 28f to 4f, 38f to 44f, 30f to 44f)
        shape(0xFFCDCEDD, 40f to 4f, 48f to 4f, 48f to 44f, 40f to 44f)
    }.build()
}
