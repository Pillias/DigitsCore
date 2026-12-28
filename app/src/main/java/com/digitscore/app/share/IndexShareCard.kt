package com.digitscore.app.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.digitscore.app.model.StreakRewards
import com.digitscore.app.ui.theme.ScorePalette
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 지금 코어 지수와 연속 기록 단계를 담은 공유 카드 (v0.9.44).
 * 인터넷 권한 없이 이미지 한 장을 만들어 Android 공유 시트로 넘깁니다.
 * 앱 이름·사용 시간·잠금 해제 수는 담지 않습니다(지수 하나 원칙과 사생활 보호).
 */
object IndexShareCard {
    const val PLAY_URL = "https://play.google.com/store/apps/details?id=com.digitscore.app"
    private const val SIZE = 1080
    private const val SHARE_DIR = "share"

    data class Content(
        val score: Int,
        val tierName: String,
        val salamanderStage: Int,
        val streakDays: Int,
        val isEn: Boolean,
        val dateText: String
    )

    /** 공유 시트에 함께 넘기는 글. 링크를 눌러 앱을 받을 수 있게 합니다. */
    fun shareText(score: Int, tierName: String, isEn: Boolean): String =
        if (isEn) "My Core Index right now: ${score}P ($tierName). It doesn't lock any app, just shows the balance of phone use and rest.\n$PLAY_URL"
        else "지금 내 코어 지수 ${score}P ($tierName). 앱을 잠그지 않고 스마트폰 사용과 휴식의 균형을 보여 줘요.\n$PLAY_URL"

    fun streakLine(stage: Int, streakDays: Int, isEn: Boolean): String {
        val s = stage.coerceIn(1, StreakRewards.MAX_STAGE)
        return when {
            streakDays <= 0 -> if (isEn) "Streak stage $s" else "연속 기록 ${s}단계"
            isEn -> "Streak stage $s · $streakDays-day streak"
            else -> "연속 기록 ${s}단계 · 연속 ${streakDays}일"
        }
    }

    /** 지수는 24시간 창이 아니라 이어지는 점수이므로 날짜만 붙입니다. */
    internal fun subtitle(dateText: String, isEn: Boolean): String =
        if (isEn) "Core Index · $dateText" else "코어 지수 · $dateText"

    fun render(context: Context, c: Content): Bitmap {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(BG)
        val accent = ScorePalette.textArgb(c.score, onDark = true)
        val bold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        fun text(size: Float, color: Int, typeface: Typeface = Typeface.DEFAULT) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size; this.color = color; this.typeface = typeface; textAlign = Paint.Align.CENTER
        }
        val cx = SIZE / 2f

        // 상단: 앱 이름과 기준
        canvas.drawText("DigitsCore", cx, 132f, text(56f, TEXT_MAIN, bold))
        val sub = subtitle(c.dateText, c.isEn)
        canvas.drawText(sub, cx, 188f, text(32f, TEXT_SUB))

        // 가운데: 홈 첫 화면과 같은 전원 버튼 게이지, 지수와 단계는 링 안쪽(가운데 막대 아래)에
        val gaugeSize = 600
        val cy = 500f
        val gauge = com.digitscore.app.ui.components.PowerGaugeBitmap.create(c.score, gaugeSize)
        canvas.drawBitmap(gauge, cx - gaugeSize / 2f, cy - gaugeSize / 2f, null)
        val unit = gaugeSize / 236f
        gauge.recycle()
        // 홈 게이지와 같게: 점수는 단계 색, 단계 이름은 흰색
        canvas.drawText(c.score.toString(), cx, cy + 36f * unit, text(64f * unit, accent, bold))
        canvas.drawText(c.tierName, cx, cy + 60f * unit, text(14f * unit, TEXT_MAIN, bold))

        // 아래: 연속 기록 단계(작은 고리가 단계만큼 참)
        val line = streakLine(c.salamanderStage, c.streakDays, c.isEn)
        val linePaint = text(40f, TEXT_MAIN, bold).apply { textAlign = Paint.Align.LEFT }
        val icon = 110
        val gap = 24f
        val rowWidth = icon + gap + linePaint.measureText(line)
        val left = cx - rowWidth / 2f
        val rowTop = 820
        val stage = c.salamanderStage.coerceIn(1, StreakRewards.MAX_STAGE)
        val stageIcon = com.digitscore.app.ui.components.PowerGaugeBitmap.create(stage * 100 / StreakRewards.MAX_STAGE, icon, tint = com.digitscore.app.ui.theme.AccentCyan) // 앱 어두운 테마의 단계 아이콘 색과 같게
        canvas.drawBitmap(stageIcon, left, rowTop.toFloat(), null)
        stageIcon.recycle()
        canvas.drawText(line, left + icon + gap, rowTop + icon / 2f + 14f, linePaint)

        // 맨 아래: 한 줄 소개
        val footer = if (c.isEn) "Never locks your apps · Get it on Google Play" else "앱을 잠그지 않는 코어 지수 · Google Play"
        canvas.drawText(footer, cx, 1010f, text(30f, TEXT_SUB))
        return bmp
    }

    /** 카드를 캐시에 저장하고 공유 시트를 엽니다. 이전 카드는 지웁니다. */
    fun share(context: Context, c: Content) {
        val dir = File(context.cacheDir, SHARE_DIR).apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "DigitsCore_${c.score}.png")
        val bmp = render(context, c)
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, shareText(c.score, c.tierName, c.isEn))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, if (c.isEn) "Share Core Index" else "코어 지수 공유").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun today(isEn: Boolean): String =
        SimpleDateFormat(if (isEn) "MMM d, yyyy" else "yyyy.M.d", if (isEn) Locale.ENGLISH else Locale.KOREAN).format(Date())

    private const val BG = 0xFF151F2E.toInt()
    private const val TEXT_MAIN = 0xFFFFFFFF.toInt()
    private const val TEXT_SUB = 0xFF9AA8BC.toInt()
}
