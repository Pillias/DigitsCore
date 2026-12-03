package com.digitscore.app.data.inbox

/**
 * 알림함 위쪽 '확인할 것'. 기록이 아니라 지금 상태라서, 사용자가 고치면 저절로 사라집니다.
 * 사용자가 직접 끈 기능(측정 끔, 화면 신호등 끔)은 문제로 보지 않습니다.
 */
enum class InboxIssue {
    /** 측정을 켜 두었는데 사용 정보 접근이 꺼짐 */
    USAGE_ACCESS,
    /** 앱 알림이 꺼져 지수 안내·목표 알림을 받을 수 없음 */
    NOTIFICATIONS,
    /** 화면 신호등을 사용자가 직접 켜 두었는데 '다른 앱 위에 표시'가 꺼짐 */
    OVERLAY;

    fun title(english: Boolean): String = when (this) {
        USAGE_ACCESS -> if (english) "Core Index is not being measured" else "코어 지수 측정이 멈췄습니다"
        NOTIFICATIONS -> if (english) "Notifications are off" else "알림이 꺼져 있습니다"
        OVERLAY -> if (english) "Screen traffic light can't show" else "화면 신호등이 켜지지 않습니다"
    }

    fun body(english: Boolean): String = when (this) {
        USAGE_ACCESS -> if (english) "Allow usage access again." else "사용 정보 접근을 다시 허용해 주세요."
        NOTIFICATIONS -> if (english) "Index notices and goal alerts can't reach you. Turn on notifications for DigitsCore."
        else "지수 안내와 목표 알림을 받을 수 없습니다. DigitsCore 알림을 켜 주세요."
        OVERLAY -> if (english) "Allow 'Display over other apps' for DigitsCore."
        else "DigitsCore의 '다른 앱 위에 표시'를 허용해 주세요."
    }

    companion object {
        fun resolve(
            trackingEnabled: Boolean,
            hasUsageAccess: Boolean,
            notificationsEnabled: Boolean,
            signalEnabled: Boolean,
            canDrawOverlays: Boolean
        ): List<InboxIssue> = buildList {
            if (trackingEnabled && !hasUsageAccess) add(USAGE_ACCESS)
            if (!notificationsEnabled) add(NOTIFICATIONS)
            if (signalEnabled && !canDrawOverlays) add(OVERLAY)
        }
    }
}
