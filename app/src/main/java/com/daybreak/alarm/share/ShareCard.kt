package com.daybreak.alarm.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/** Data shown on the Wordle-style morning card. */
data class MorningResult(
    val dayNumber: Long,
    val timeText: String,
    val tries: Int,
    val seconds: Int,
    val streak: Int,
    val questionText: String?,
    val daily: Boolean,
)

object ShareCard {

    private const val W = 1080
    private const val H = 1350

    fun share(ctx: Context, r: MorningResult) {
        val file = render(ctx, r)
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
        val squares = "🟥".repeat((r.tries - 1).coerceAtMost(4)) + "🟩"
        val text = buildString {
            append(if (r.daily) "Daybreak #${r.dayNumber} ☀ " else "Daybreak ☀ ")
            append("Up at ${r.timeText} $squares ${r.seconds}s")
            if (r.streak > 1) append(" 🔥${r.streak}")
            if (r.daily && r.questionText != null) append("\n\nToday's question: ${r.questionText}")
            append("\nCan you get it first try? https://play.google.com/store/apps/details?id=${ctx.packageName}")
        }
        val send = Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, text)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(
            Intent.createChooser(send, "Share your morning").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    private fun render(ctx: Context, r: MorningResult): File {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Dawn sky
        paint.shader = LinearGradient(
            0f, 0f, 0f, H.toFloat(),
            intArrayOf(0xFF1B1F4B.toInt(), 0xFF2D2A6B.toInt(), 0xFFFF8A65.toInt(), 0xFFFFD08A.toInt()),
            floatArrayOf(0f, 0.35f, 0.78f, 1f),
            Shader.TileMode.CLAMP,
        )
        c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), paint)

        // Rising sun with glow
        val sunX = W / 2f
        val sunY = H * 0.80f
        paint.shader = RadialGradient(sunX, sunY, 520f, 0x66FFE3A3, 0x00FFE3A3, Shader.TileMode.CLAMP)
        c.drawCircle(sunX, sunY, 520f, paint)
        paint.shader = RadialGradient(sunX - 60f, sunY - 60f, 300f, 0xFFFFF8E1.toInt(), 0xFFFF9A4D.toInt(), Shader.TileMode.CLAMP)
        c.drawCircle(sunX, sunY, 220f, paint)
        paint.shader = null
        paint.color = 0xFF0B1030.toInt()
        c.drawRect(0f, H * 0.84f, W.toFloat(), H.toFloat(), paint)

        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textAlign = Paint.Align.CENTER
        }

        text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        text.textSize = 44f
        text.letterSpacing = 0.25f
        c.drawText(if (r.daily) "DAYBREAK  #${r.dayNumber}" else "DAYBREAK", W / 2f, 170f, text)

        text.letterSpacing = 0f
        text.typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)
        text.textSize = 230f
        c.drawText(r.timeText, W / 2f, 430f, text)

        text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        text.textSize = 48f
        text.alpha = 230
        c.drawText(if (r.daily) "Up and answered today's question" else "Up and solved my wake-up mission", W / 2f, 530f, text)

        // Tries as squares: red for misses, green for the hit.
        val total = r.tries.coerceIn(1, 5)
        val sq = 92f
        val gap = 22f
        val rowW = total * sq + (total - 1) * gap
        var x = (W - rowW) / 2f
        val y = 610f
        val box = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until total) {
            box.color = if (i == total - 1) 0xFF5BE7A9.toInt() else 0xFFFF6B8B.toInt()
            c.drawRoundRect(RectF(x, y, x + sq, y + sq), 22f, 22f, box)
            x += sq + gap
        }

        text.alpha = 255
        text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        text.textSize = 56f
        val line = buildString {
            append("⏱ ${r.seconds}s")
            if (r.streak > 0) append("    🔥 ${r.streak}-day streak")
        }
        c.drawText(line, W / 2f, 800f, text)

        text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        text.textSize = 40f
        text.alpha = 220
        c.drawText("Can you beat my morning?", W / 2f, H - 120f, text)
        text.textSize = 34f
        c.drawText("Daybreak · the alarm with one question a day", W / 2f, H - 70f, text)

        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "daybreak_morning.png")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        return file
    }
}
