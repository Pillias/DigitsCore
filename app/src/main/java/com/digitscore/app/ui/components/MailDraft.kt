package com.digitscore.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.digitscore.app.model.GradeChangeRequest

/** 내용을 미리 채운 메일 초안을 엽니다. 보내기는 사용자가 메일 앱에서 직접 합니다. */
internal fun openMailDraft(context: Context, subject: String, body: String, english: Boolean) {
    val uri = Uri.parse(
        "mailto:${GradeChangeRequest.EMAIL}?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}"
    )
    val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
        putExtra(Intent.EXTRA_EMAIL, arrayOf(GradeChangeRequest.EMAIL))
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val opened = runCatching { context.startActivity(intent) }.isSuccess
    if (!opened) {
        // 메일 앱이 없으면 내용을 복사하고 주소를 알려 줍니다.
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(subject, "$subject\n\n$body"))
        Toast.makeText(
            context,
            if (english) "No mail app found. The message was copied. Please send it to ${GradeChangeRequest.EMAIL}."
            else "메일 앱이 없어 내용을 복사했어요. ${GradeChangeRequest.EMAIL}로 보내 주세요.",
            Toast.LENGTH_LONG
        ).show()
    }
}
