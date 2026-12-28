package com.digitscore.app.ui.onboarding

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.digitscore.app.data.UsageStatsHelper
import com.digitscore.app.ui.MainActivity
import com.digitscore.app.ui.components.PowerGaugeTrack
import com.digitscore.app.ui.components.ResponsiveContent
import com.digitscore.app.ui.components.drawPowerGauge
import com.digitscore.app.ui.privacy.PrivacyPolicyDialog
import com.digitscore.app.ui.theme.DigitsShape
import com.digitscore.app.ui.theme.DigitsTextSize
import com.digitscore.app.ui.theme.ScoreGreen

/**
 * 첫 실행 화면. 로고와 이름, 왜 허용이 필요한지 한 줄만 보여 줍니다. [시작하기]를 누르면 사용 정보 접근 화면이 바로 열리고,
 * 켜는 순간 앱으로 돌아와 알림 허용을 묻고 홈으로 넘어갑니다([OnboardingFlow]).
 * 화면 신호등(오버레이)은 설정에서 그 기능을 켤 때, 배터리 예외는 설정 > 일반에서 안내합니다.
 */
@Composable
fun OnboardingScreen(
    onNavigateToDashboard: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH

    // 설정 화면에 다녀오는 동안 앱이 다시 만들어져도 이어 가도록 저장합니다.
    var started by rememberSaveable { mutableStateOf(false) }
    var notificationAsked by rememberSaveable { mutableStateOf(false) }
    var returnedWithoutAccess by rememberSaveable { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var showPrivacyPolicy by remember { mutableStateOf(false) }
    var showBlockedHelp by remember { mutableStateOf(false) }

    fun finish() {
        if (finished) return
        finished = true
        onNavigateToDashboard()
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { finish() }
    )

    fun advance(openSettings: Boolean) {
        when (OnboardingFlow.next(UsageStatsHelper.hasUsageStatsPermission(context), !notificationGranted(context), notificationAsked)) {
            OnboardingFlow.Step.USAGE_ACCESS -> if (openSettings) launchUsageAccessSettings(context) else returnedWithoutAccess = true
            OnboardingFlow.Step.NOTIFICATION -> {
                notificationAsked = true
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            OnboardingFlow.Step.DONE -> finish()
        }
    }

    val advanceNow by rememberUpdatedState(::advance)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            // 알림 창이 떠 있다 닫힐 때의 ON_RESUME은 결과(onResult)가 처리합니다.
            if (event == Lifecycle.Event.ON_RESUME && started && !notificationAsked) advanceNow(false)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // 스위치를 켜는 순간 뒤로 가기를 누르지 않아도 앱으로 돌아옵니다. 기기가 막으면 뒤로 와도 이어집니다.
    DisposableEffect(started) {
        val stop = if (started) returnWhenUsageAccessGranted(context) else null
        onDispose { stop?.invoke() }
    }

    ResponsiveContent(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                StartIcon()
                Spacer(Modifier.height(24.dp))
                Text(
                    text = "DigitsCore",
                    fontSize = DigitsTextSize.displayLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (isEn) "Your phone use and rest in one score.\nSee if today beats yesterday."
                    else "폰 사용과 휴식을 점수 하나로 보고\n어제의 나와 비교해요",
                    fontSize = DigitsTextSize.emphasis,
                    lineHeight = 22.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = when {
                    returnedWithoutAccess -> if (isEn) "Switch on DigitsCore to get your score" else "DigitsCore를 켜야 점수를 볼 수 있어요"
                    isEn -> "On the next screen, switch on DigitsCore so it can see which apps you use and for how long"
                    else -> "다음 화면에서 DigitsCore를 켜 주세요\n어떤 앱을 얼마나 썼는지 보고 점수를 만들어요"
                },
                fontSize = DigitsTextSize.body,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (returnedWithoutAccess) {
                Text(
                    text = when {
                        showBlockedHelp -> if (isEn) "Settings > Apps > DigitsCore > ⋮ > Allow restricted settings, then try again"
                        else "설정 > 애플리케이션 > DigitsCore > ⋮ > 제한된 설정 허용을 누른 뒤 다시 켜 주세요"
                        isEn -> "Can't switch it on?"
                        else -> "스위치가 눌리지 않나요?"
                    },
                    fontSize = DigitsTextSize.label,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable(role = Role.Button) { showBlockedHelp = true }.padding(8.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = {
                    started = true
                    // 알림 창이 결과 없이 닫힌 경우(앱이 다시 만들어진 경우)에도 여기서 이어 갑니다.
                    advance(openSettings = true)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = DigitsShape.lg
            ) {
                Text(
                    text = when {
                        returnedWithoutAccess -> if (isEn) "Switch it on" else "켜러 가기"
                        isEn -> "Get started"
                        else -> "시작하기"
                    },
                    fontSize = DigitsTextSize.emphasis,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                modifier = Modifier
                    .padding(top = 12.dp)
                    .clickable(role = Role.Button) { showPrivacyPolicy = true }
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.outline
                )
                Text(
                    text = if (isEn) "Your history stays on this phone" else "기록은 이 휴대폰에만 저장돼요",
                    fontSize = DigitsTextSize.label,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }

    if (showPrivacyPolicy) {
        PrivacyPolicyDialog(onDismiss = { showPrivacyPolicy = false })
    }
}

/**
 * 녹색 앱 아이콘. 고리가 한 번 차오른 뒤 점수처럼 천천히 오르내립니다.
 * 기기에서 애니메이션을 꺼 두었으면 다 찬 모양으로 멈춰 있습니다.
 */
@Composable
private fun StartIcon() {
    val context = LocalContext.current
    val animate = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    val ring = remember { Animatable(if (animate) 0f else RING_HIGH) }
    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        ring.animateTo(RING_HIGH, tween(durationMillis = 1_400, easing = FastOutSlowInEasing))
        ring.animateTo(
            RING_LOW,
            infiniteRepeatable(tween(durationMillis = 2_200, easing = FastOutSlowInEasing), RepeatMode.Reverse)
        )
    }
    Box(
        modifier = Modifier
            .size(128.dp)
            .background(Color(0xFF151F2E), DigitsShape.xl),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(104.dp)) { drawPowerGauge(ring.value, PowerGaugeTrack.dark, tint = ScoreGreen) }
    }
}

private const val RING_HIGH = 92f
private const val RING_LOW = 70f

/**
 * 사용 정보 접근이 켜지는 순간 설정 화면 위로 앱을 다시 띄웁니다. 돌려받은 함수로 지켜보기를 멈춥니다.
 */
private fun returnWhenUsageAccessGranted(context: Context): () -> Unit {
    val appOps = context.getSystemService(AppOpsManager::class.java) ?: return {}
    val main = Handler(Looper.getMainLooper())
    var active = true
    val listener = AppOpsManager.OnOpChangedListener { _, _ ->
        main.post {
            if (active && UsageStatsHelper.hasUsageStatsPermission(context)) {
                active = false
                runCatching {
                    context.startActivity(
                        Intent(context, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    )
                }
            }
        }
    }
    runCatching { appOps.startWatchingMode(AppOpsManager.OPSTR_GET_USAGE_STATS, context.packageName, listener) }
    return {
        active = false
        runCatching { appOps.stopWatchingMode(listener) }
    }
}

private fun notificationGranted(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
    } else true

internal fun launchUsageAccessSettings(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        try {
            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        } catch (_: Exception) {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            })
        }
    }
}

internal fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
    return powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: true
}

/** 배터리 최적화 예외 목록 화면을 엽니다. (직접 예외 요청 권한은 사용하지 않습니다) */
internal fun launchBatteryOptimizationSettings(context: Context) {
    val intents = listOf(
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
    )
    for (intent in intents) {
        val opened = runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
        if (opened) return
    }
}
