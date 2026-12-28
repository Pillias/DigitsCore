package com.digitscore.app.ui

import com.digitscore.app.BuildConfig

import android.os.Bundle
import android.content.Context
import android.content.Intent
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.digitscore.app.i18n.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.lifecycleScope
import com.digitscore.app.data.DigitsDatabase
import com.digitscore.app.data.UsageStatsHelper
import com.digitscore.app.data.entity.UserSettingsEntity
import com.digitscore.app.data.security.DatabaseEncryptionManager
import com.digitscore.app.service.TrackerForegroundService
import com.digitscore.app.i18n.AppLocale
import com.digitscore.app.R
import androidx.compose.ui.res.stringResource
import com.digitscore.app.ui.dashboard.DashboardScreen
import com.digitscore.app.ui.navigation.Screen
import com.digitscore.app.ui.onboarding.OnboardingScreen
import com.digitscore.app.ui.settings.AppWeightSettingsScreen
import com.digitscore.app.ui.settings.PresetModeScreen
import com.digitscore.app.ui.statistics.StatisticsScreen
import com.digitscore.app.ui.theme.AppTheme
import com.digitscore.app.ui.theme.AppThemeMode
import com.digitscore.app.ui.theme.DigitsCoreTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_SHOW_MORNING_BRIEFING = "com.digitscore.app.extra.SHOW_MORNING_BRIEFING"
        const val EXTRA_SHOW_WEEKLY_REPORT = "com.digitscore.app.extra.SHOW_WEEKLY_REPORT"
    }

    private var forceShowMorningBriefing by mutableStateOf(false)
    private var forceShowWeeklyReport by mutableStateOf(false)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(com.digitscore.app.widget.WidgetUseStore.EXTRA_FROM_WIDGET, false) == true) {
            // 최근 앱 목록에서 다시 열면 처음 Intent가 그대로 오므로 세지 않습니다.
            if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) {
                com.digitscore.app.widget.WidgetUseStore.recordTap(applicationContext)
            }
            intent.removeExtra(com.digitscore.app.widget.WidgetUseStore.EXTRA_FROM_WIDGET)
        }
        if (intent?.getBooleanExtra(EXTRA_SHOW_MORNING_BRIEFING, false) == true) {
            forceShowMorningBriefing = true
            // 처리한 요청은 지워 화면 회전·다크모드·언어 변경으로 Activity가 다시 만들어져도
            // 브리핑이 또 열리지 않게 합니다.
            intent.removeExtra(EXTRA_SHOW_MORNING_BRIEFING)
        }
        if (intent?.action == com.digitscore.app.notification.ScoreNotificationManager.ACTION_OPEN_WEEKLY_REPORT ||
            intent?.getBooleanExtra(EXTRA_SHOW_WEEKLY_REPORT, false) == true) {
            forceShowWeeklyReport = true
            intent.removeExtra(EXTRA_SHOW_WEEKLY_REPORT)
        }
        // 아래 두 분기는 에뮬레이터 캡처·점검용입니다. 출시 빌드에서는 다른 앱이 보낸 인텐트로 실행되지 않게 막습니다.
        if (BuildConfig.DEBUG && intent?.getBooleanExtra("show_goal_limit_notification", false) == true) {
            val baseGoal = com.digitscore.app.data.DailyGoalStore.getGoal(this)
                ?: com.digitscore.app.model.DailyGoal(dateString = com.digitscore.app.data.DailyGoalStore.getLogicalDateString())
            val goal = baseGoal.copy(
                targetPackageName = com.digitscore.app.model.DailyGoal.PACKAGE_ALL_MANAGED,
                appLimitMinutes = 30
            )
            com.digitscore.app.notification.ScoreNotificationManager.showGoalLimitReachedNotification(this, goal)
            intent.removeExtra("show_goal_limit_notification")
        }
        if (BuildConfig.DEBUG && intent?.getBooleanExtra("pin_widget", false) == true) {
            val appWidgetManager = getSystemService(android.appwidget.AppWidgetManager::class.java)
            val receiver = when (intent.getStringExtra("widget_kind")) {
                "1x1" -> com.digitscore.app.widget.ScoreWidgetSmallReceiver::class.java
                "2x1" -> com.digitscore.app.widget.ScoreWidgetBarReceiver::class.java
                "4x2" -> com.digitscore.app.widget.ScoreWidgetLargeReceiver::class.java
                else -> com.digitscore.app.widget.ScoreWidgetReceiver::class.java
            }
            val myProvider = android.content.ComponentName(this, receiver)
            if (appWidgetManager != null && appWidgetManager.isRequestPinAppWidgetSupported) {
                appWidgetManager.requestPinAppWidget(myProvider, null, null)
            }
            intent.removeExtra("pin_widget")
        }
    }

    override fun onResume() {
        super.onResume()
        // 앱을 열었으면 지난 안내 알림은 본 것으로 치웁니다(내용은 앱 알림함에 남음). 아이콘 배지도 함께 사라집니다.
        com.digitscore.app.notification.ScoreNotificationManager.clearSeenNotifications(this)
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 재생성(savedInstanceState != null) 시에는 이미 처리한 알림 요청을 다시 처리하지 않습니다.
        if (savedInstanceState == null) handleIntent(intent)

        val hasPermission = UsageStatsHelper.hasUsageStatsPermission(this)

        setContent {
            var themeMode by remember {
                mutableStateOf(AppTheme.currentMode(this@MainActivity))
            }
            val systemIsDark = isSystemInDarkTheme()
            DigitsCoreTheme(darkTheme = themeMode.usesDarkColors(systemIsDark)) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    var retryAttempt by remember { mutableIntStateOf(0) }
                    val startupState by produceState<DatabaseStartupState>(
                        initialValue = DatabaseStartupState.Initializing,
                        key1 = retryAttempt
                    ) {
                        value = initializeDatabase(hasPermission)
                    }

                    when (val state = startupState) {
                        DatabaseStartupState.Initializing -> DatabaseInitializingScreen()
                        is DatabaseStartupState.Error -> DatabaseStartupErrorScreen(
                            message = state.message,
                            onRetry = { retryAttempt++ }
                        )
                        DatabaseStartupState.Ready -> {
                            val navController = rememberNavController()
                            // 권한만 있고 시작하기를 끝내지 않은 경우(설정 화면에서 허용한 뒤 앱이 다시 만들어진 경우)에도
                            // 첫 화면으로 돌아가야 추적이 켜집니다.
                            val startDestination = remember {
                                if (hasPermission && com.digitscore.app.data.UsageHistoryImporter.isFirstTrackingStarted(applicationContext)) {
                                    Screen.Dashboard.route
                                } else {
                                    Screen.Onboarding.route
                                }
                            }
                            NavHost(
                                navController = navController,
                                startDestination = startDestination
                            ) {
                                composable(Screen.Onboarding.route) {
                                    OnboardingScreen(
                                        onNavigateToDashboard = {
                                            lifecycleScope.launch {
                                                // 홈이 처음 그려질 때 시작 시각을 읽으므로, 저장을 마친 뒤에 넘어갑니다.
                                                kotlinx.coroutines.withContext(Dispatchers.IO) {
                                                    val dao = DigitsDatabase.getInstance(applicationContext).settingsDao()
                                                    val current = dao.getSettings() ?: UserSettingsEntity()
                                                    dao.insertOrUpdateSettings(current.copy(isTrackingEnabled = true))
                                                    com.digitscore.app.data.UsageHistoryImporter.markFirstTrackingStarted(applicationContext)
                                                    TrackerForegroundService.start(applicationContext)
                                                }
                                                navController.navigate(Screen.Dashboard.route) {
                                                    popUpTo(Screen.Onboarding.route) { inclusive = true }
                                                }
                                            }
                                        }
                                    )
                                }

                                composable(Screen.Dashboard.route) {
                                    DashboardScreen(
                                        onNavigateToStatistics = {
                                            navController.navigate(Screen.Statistics.route)
                                        },
                                        onNavigateToNotificationStatistics = {
                                            navController.navigate(Screen.NotificationStatistics.route)
                                        },
                                        onNavigateToAppSettings = {
                                            navController.navigate(Screen.AppSettings.route)
                                        },
                                        onNavigateToPresetSettings = {
                                            navController.navigate(Screen.PresetSettings.route)
                                        },
                                        forceShowMorningBriefing = forceShowMorningBriefing,
                                        onMorningBriefingHandled = {
                                            forceShowMorningBriefing = false
                                        }
                                    )
                                }

                                composable(Screen.Statistics.route) {
                                    StatisticsScreen(
                                        onNavigateBack = {
                                            navController.popBackStack()
                                        }
                                    )
                                }

                                composable(Screen.NotificationStatistics.route) {
                                    StatisticsScreen(
                                        onNavigateBack = {
                                            navController.popBackStack()
                                        },
                                        openNotifications = true
                                    )
                                }

                                composable(Screen.AppSettings.route) {
                                    AppWeightSettingsScreen(
                                        onNavigateBack = {
                                            navController.popBackStack()
                                        }
                                    )
                                }

                                composable(Screen.PresetSettings.route) {
                                    PresetModeScreen(
                                        onNavigateBack = {
                                            navController.popBackStack()
                                        },
                                        onThemeModeChanged = { selectedMode: AppThemeMode ->
                                            AppTheme.saveMode(applicationContext, selectedMode)
                                            themeMode = selectedMode
                                        }
                                    )
                                }
                            }
                            if (forceShowWeeklyReport) {
                                com.digitscore.app.ui.dashboard.WeeklyReportDialog(
                                    onDismiss = { forceShowWeeklyReport = false },
                                    onOpenStatistics = { navController.navigate(Screen.Statistics.route) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private suspend fun initializeDatabase(hasPermission: Boolean): DatabaseStartupState =
        withContext(Dispatchers.IO) {
            openDatabase(hasPermission, allowPlaintextRestore = true)
        }

    private suspend fun openDatabase(
        hasPermission: Boolean,
        allowPlaintextRestore: Boolean
    ): DatabaseStartupState {
        return try {
            val database = DigitsDatabase.getInstance(applicationContext)
            // Room은 build()만으로 파일을 열지 않으므로 여기서 암호와 스키마까지 검증합니다.
            database.openHelper.writableDatabase
            DigitsDatabase.finalizeSuccessfulOpen(applicationContext)
            if (hasPermission) {
                val settings = database.settingsDao().getSettings()
                if (settings?.isTrackingEnabled == true) {
                    // 시작 기록이 생기기 전(0.9.35 이전)에 설치한 사용자도 첫 화면을 다시 보지 않게 합니다.
                    com.digitscore.app.data.UsageHistoryImporter.markFirstTrackingStarted(applicationContext)
                    TrackerForegroundService.start(applicationContext)
                }
            }
            DatabaseStartupState.Ready
        } catch (error: Exception) {
            recoverOrShowDatabaseError(error, hasPermission, allowPlaintextRestore)
        } catch (error: LinkageError) {
            recoverOrShowDatabaseError(error, hasPermission, allowPlaintextRestore)
        }
    }

    private suspend fun recoverOrShowDatabaseError(
        error: Throwable,
        hasPermission: Boolean,
        allowPlaintextRestore: Boolean
    ): DatabaseStartupState {
        if (allowPlaintextRestore &&
            DigitsDatabase.restorePlaintextAfterOpenFailure(applicationContext, error)
        ) {
            return openDatabase(hasPermission, allowPlaintextRestore = false)
        }
        DatabaseEncryptionManager.markUnavailable(error)
        val message = if (error is LinkageError) {
            getString(R.string.database_security_component_error)
        } else {
            error.message ?: getString(R.string.database_open_error)
        }
        return DatabaseStartupState.Error(message)
    }
}

private sealed interface DatabaseStartupState {
    data object Initializing : DatabaseStartupState
    data object Ready : DatabaseStartupState
    data class Error(val message: String) : DatabaseStartupState
}

@androidx.compose.runtime.Composable
private fun DatabaseInitializingScreen() {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator()
        Text(
            text = stringResource(R.string.database_preparing),
            modifier = Modifier.padding(top = 16.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@androidx.compose.runtime.Composable
private fun DatabaseStartupErrorScreen(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.database_open_failed_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(R.string.database_preserved_message, message),
            modifier = Modifier.padding(vertical = 16.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Button(onClick = onRetry) {
            Text(stringResource(R.string.retry))
        }
    }
}
