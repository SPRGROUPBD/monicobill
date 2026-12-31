package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import kotlin.math.max

object ImageCodec {
  fun uriToDataUrl(context: Context, uri: Uri, maxDim: Int = 720, quality: Int = 75): String? {
    return runCatching {
      context.contentResolver.openInputStream(uri)?.use { stream ->
        val decoded = BitmapFactory.decodeStream(stream) ?: return null
        val scale = max(decoded.width, decoded.height).let { if (it > maxDim) maxDim.toFloat() / it else 1f }
        val bmp = if (scale < 1f) {
          Bitmap.createScaledBitmap(
            decoded,
            (decoded.width * scale).toInt().coerceAtLeast(1),
            (decoded.height * scale).toInt().coerceAtLeast(1),
            true,
          )
        } else decoded
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, quality, out)
        val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        "data:image/jpeg;base64,$b64"
      }
    }.getOrNull()
  }

  fun decodeDataUrl(dataUrl: String?): ImageBitmap? {
    if (dataUrl.isNullOrBlank()) return null
    return runCatching {
      val clean = dataUrl.substringAfter("base64,", dataUrl)
      val bytes = Base64.decode(clean, Base64.DEFAULT)
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
  }

  fun strokesToPngDataUrl(
    strokes: List<List<Offset>>,
    canvasW: Float,
    canvasH: Float,
    outW: Int = 360,
    outH: Int = 120,
  ): String {
    val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(Color.WHITE)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(15, 23, 42)
      style = Paint.Style.STROKE
      strokeWidth = 3.2f
      strokeCap = Paint.Cap.ROUND
      strokeJoin = Paint.Join.ROUND
    }
    val sx = if (canvasW > 0f) outW / canvasW else 1f
    val sy = if (canvasH > 0f) outH / canvasH else 1f
    strokes.forEach { pts ->
      if (pts.isNotEmpty()) {
        val path = Path()
        path.moveTo(pts.first().x * sx, pts.first().y * sy)
        for (i in 1 until pts.size) {
          path.lineTo(pts[i].x * sx, pts[i].y * sy)
        }
        c.drawPath(path, paint)
      }
    }
    val out = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.PNG, 90, out)
    return "data:image/png;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
  }
}
