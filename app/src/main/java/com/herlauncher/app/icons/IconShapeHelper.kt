package com.herlauncher.app.icons

import android.graphics.Path
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import com.herlauncher.app.model.IconShape

object IconShapeHelper {

    fun toComposeShape(shape: IconShape): Shape = when (shape) {
        IconShape.CIRCLE -> CircleShape
        IconShape.ROUNDED_SQUARE -> RoundedCornerShape(percent = 28)
        IconShape.TEARDROP -> RoundedCornerShape(
            topStartPercent = 50,
            topEndPercent = 50,
            bottomStartPercent = 50,
            bottomEndPercent = 14
        )
        IconShape.SQUIRCLE -> GenericShape { size, _ ->
            addPath(createSquirclePath(size.width, size.height).asComposePath())
        }
        IconShape.PEBBLE -> GenericShape { size, _ ->
            addPath(createPebblePath(size.width, size.height).asComposePath())
        }
        IconShape.SCALLOPED -> GenericShape { size, _ ->
            addPath(createScallopedPath(size.width, size.height).asComposePath())
        }
    }

    fun createAndroidPath(shape: IconShape, sizePx: Float): Path {
        return when (shape) {
            IconShape.CIRCLE -> Path().apply {
                addOval(0f, 0f, sizePx, sizePx, Path.Direction.CW)
            }
            IconShape.ROUNDED_SQUARE -> Path().apply {
                val r = sizePx * 0.28f
                addRoundRect(0f, 0f, sizePx, sizePx, r, r, Path.Direction.CW)
            }
            IconShape.TEARDROP -> Path().apply {
                val rBig = sizePx * 0.50f
                val rSmall = sizePx * 0.14f
                addRoundRect(
                    0f, 0f, sizePx, sizePx,
                    floatArrayOf(rBig, rBig, rBig, rBig, rSmall, rSmall, rBig, rBig),
                    Path.Direction.CW
                )
            }
            IconShape.SQUIRCLE -> createSquirclePath(sizePx, sizePx)
            IconShape.PEBBLE -> createPebblePath(sizePx, sizePx)
            IconShape.SCALLOPED -> createScallopedPath(sizePx, sizePx)
        }
    }

    private fun createSquirclePath(w: Float, h: Float): Path {
        val cx = w / 2f
        val cy = h / 2f
        val rx = w / 2f
        val ry = h / 2f
        val k = 0.90f
        return Path().apply {
            moveTo(cx, 0f)
            cubicTo(cx + rx * k, 0f, w, cy - ry * k, w, cy)
            cubicTo(w, cy + ry * k, cx + rx * k, h, cx, h)
            cubicTo(cx - rx * k, h, 0f, cy + ry * k, 0f, cy)
            cubicTo(0f, cy - ry * k, cx - rx * k, 0f, cx, 0f)
            close()
        }
    }

    private fun createPebblePath(w: Float, h: Float): Path {
        return Path().apply {
            moveTo(w * 0.52f, h * 0.02f)
            cubicTo(w * 0.88f, h * 0.02f, w * 0.98f, h * 0.24f, w * 0.97f, h * 0.54f)
            cubicTo(w * 0.96f, h * 0.86f, w * 0.76f, h * 0.98f, w * 0.46f, h * 0.98f)
            cubicTo(w * 0.16f, h * 0.98f, h * 0.02f, h * 0.78f, h * 0.03f, h * 0.48f)
            cubicTo(w * 0.04f, h * 0.18f, w * 0.22f, h * 0.02f, w * 0.52f, h * 0.02f)
            close()
        }
    }

    private fun createScallopedPath(w: Float, h: Float, petals: Int = 12): Path {
        val cx = w / 2f
        val cy = h / 2f
        val baseR = minOf(w, h) * 0.455f
        val amp = minOf(w, h) * 0.045f
        val steps = petals * 12
        return Path().apply {
            for (i in 0..steps) {
                val theta = (i.toFloat() / steps.toFloat()) * (Math.PI.toFloat() * 2f)
                val r = baseR + amp * kotlin.math.cos(petals * theta)
                val x = cx + r * kotlin.math.cos(theta)
                val y = cy + r * kotlin.math.sin(theta)
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
    }
}
