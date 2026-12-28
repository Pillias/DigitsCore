package com.digitscore.app.ui.onboarding

/**
 * 첫 실행 순서. [시작하기] 한 번이면 남은 단계가 스스로 이어지고, 사용자는 Android가 직접 물어야 하는 두 가지
 * (사용 정보 접근 스위치, 알림 허용)만 누릅니다. 중간에 우리 앱의 시트나 '계속' 버튼은 두지 않습니다.
 */
object OnboardingFlow {
    enum class Step { USAGE_ACCESS, NOTIFICATION, DONE }

    /** 알림은 한 번만 묻고, 허용하지 않아도 시작합니다(나중에 알림함 '확인할 것'에서 켤 수 있음). */
    fun next(hasUsageAccess: Boolean, needsNotification: Boolean, notificationAsked: Boolean): Step = when {
        !hasUsageAccess -> Step.USAGE_ACCESS
        needsNotification && !notificationAsked -> Step.NOTIFICATION
        else -> Step.DONE
    }
}
