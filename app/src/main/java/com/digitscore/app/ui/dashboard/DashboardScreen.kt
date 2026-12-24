package com.digitscore.app.ui.dashboard

import com.digitscore.app.ui.theme.tile
import com.digitscore.app.ui.theme.BenchmarkChartStyle
import com.digitscore.app.ui.components.tapWithoutDrag
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.composed
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.ui.graphics.graphicsLayer
import com.digitscore.app.ui.theme.DigitsTextSize
import com.digitscore.app.ui.theme.DigitsShape
import com.digitscore.app.ui.theme.ScoreRedText
import com.digitscore.app.ui.theme.ScoreOrangeText
import com.digitscore.app.ui.theme.ScoreYellowText
import com.digitscore.app.ui.theme.ScoreGreenText
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Share
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import com.digitscore.app.i18n.Text
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.digitscore.app.i18n.AppLocale
import com.digitscore.app.data.entity.CoreIndexSampleEntity
import com.digitscore.app.data.ScreenTimeReconciliationCalculator
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.digitscore.app.data.DigitsDatabase
import com.digitscore.app.R
import com.digitscore.app.i18n.localizedGrade
import com.digitscore.app.i18n.coachActionText
import com.digitscore.app.i18n.UiTranslator
import com.digitscore.app.data.AppUsageInsights
import com.digitscore.app.data.UnlockInsights
import com.digitscore.app.data.UsageStatsHelper
import com.digitscore.app.data.entity.AppWeightEntity
import com.digitscore.app.model.ScoreTier
import com.digitscore.app.engine.RollingScoreDetail
import com.digitscore.app.engine.ScoreFlow
import com.digitscore.app.engine.CoreIndexGuidance
import com.digitscore.app.engine.CoreIndexCause
import com.digitscore.app.engine.CoreIndexRecommendation
import com.digitscore.app.model.AppCategoryType
import com.digitscore.app.model.AppUsage
import com.digitscore.app.service.TrackerForegroundService
import com.digitscore.app.ui.theme.ScoreGreen
import com.digitscore.app.ui.theme.ScoreOrange
import com.digitscore.app.ui.theme.ScoreRed
import com.digitscore.app.ui.theme.ScoreYellow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import com.digitscore.app.ui.components.coreIndexTierColor
import com.digitscore.app.ui.components.DetailChevron
import com.digitscore.app.ui.components.CoreIndexGauge
import com.digitscore.app.ui.components.InformationDetailDialog
import com.digitscore.app.ui.components.ResponsiveContent
import com.digitscore.app.ui.components.SectionHeading
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.runtime.mutableLongStateOf

private fun points(value: Double) = String.format(Locale.getDefault(), "%.1f", value)

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun DashboardScreen(
    onNavigateToStatistics: () -> Unit,
    onNavigateToNotificationStatistics: () -> Unit = onNavigateToStatistics,
    onNavigateToAppSettings: () -> Unit,
    onNavigateToPresetSettings: () -> Unit,
    forceShowMorningBriefing: Boolean = false,
    onMorningBriefingHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember { DigitsDatabase.getInstance(context) }
    val viewModel: DashboardViewModel = viewModel()
    val scoreDetail by viewModel.scoreDetail.collectAsState()
    val rollingScoreDetail by viewModel.rollingScoreDetail.collectAsState()
    val appsUsage by viewModel.appsUsage.collectAsState()
    val rollingUsageSummary by viewModel.rollingUsageSummary.collectAsState()
    val unlockCount by viewModel.unlockCount.collectAsState()
    val guidance by viewModel.coreIndexGuidance.collectAsState()
    val dailyGoal by viewModel.dailyGoal.collectAsState()
    val yesterdaySummary by viewModel.yesterdaySummary.collectAsState()
    val yesterdayGoalResult by viewModel.yesterdayGoalResult.collectAsState()
    val rewardState by viewModel.rewardState.collectAsState()
    val trackingProblem = rememberTrackingProblem()
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(60_000L)
        }
    }
    val rolling24hStart = remember(nowMillis / (5 * 60_000L)) { nowMillis - 24L * 3600_000L }
    val rollingSamples by remember(rolling24hStart) {
        db.coreIndexSampleDao().observeSince(rolling24hStart)
    }.collectAsState(emptyList())

    // 모달 / 다이얼로그 상태 관리
    var showScoreDetailModal by remember { mutableStateOf(false) }
    var showScreenTimeModal by remember { mutableStateOf(false) }
    var showUnlockModal by remember { mutableStateOf(false) }
    var showDistractingModal by remember { mutableStateOf(false) }
    var selectedAppDetail by remember { mutableStateOf<AppUsage?>(null) }
    var showAllAppsModal by remember { mutableStateOf(false) }
    var showGuidanceModal by remember { mutableStateOf(false) }
    var showMorningDialog by remember { mutableStateOf(false) }
    // 업데이트 후 안내 (한 번만). 아침 브리핑이 뜬 실행에서는 겹치지 않게 다음 실행으로 미룹니다.
    var whatsNew by remember { mutableStateOf<com.digitscore.app.data.release.ReleaseNote?>(null) }
    var showHistoryFromWhatsNew by remember { mutableStateOf(false) }
    var briefingShownThisRun by remember { mutableStateOf(false) }
    LaunchedEffect(showMorningDialog) { if (showMorningDialog) { briefingShownThisRun = true; whatsNew = null } }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1_500L)
        if (briefingShownThisRun || showMorningDialog) return@LaunchedEffect
        val version = com.digitscore.app.BuildConfig.VERSION_NAME
        // 업데이트 소식은 팝업으로 띄우지 않고 알림함에 한 줄 남깁니다(설정 > 업데이트 기록에도 있음).
        if (com.digitscore.app.data.release.WhatsNewStore.shouldShow(context, version)) {
            com.digitscore.app.data.release.WhatsNewStore.markSeen(context, version)
            val english = com.digitscore.app.i18n.AppLocale.isEnglish(context)
            val note = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.digitscore.app.data.release.ReleaseNotes.find(context, english, version)
            }
            if (note != null && !note.quiet) {
                com.digitscore.app.data.inbox.InboxStore.record(
                    context,
                    com.digitscore.app.data.inbox.InboxKind.UPDATE,
                    title = if (english) "Updated to v$version" else "v$version 업데이트",
                    body = note.summary.replace("**", ""),
                    key = version
                )
            }
        }
    }
    var showEditGoalsFromTopBar by remember { mutableStateOf(false) }
    var showInbox by remember { mutableStateOf(false) }
    val inboxState = com.digitscore.app.ui.inbox.rememberInboxState()

    // 외부 Intent(첫 잠금 해제 / 헤드업 탭)로부터 강제 호출 시 즉시 팝업 트리거
    LaunchedEffect(forceShowMorningBriefing) {
        if (forceShowMorningBriefing && com.digitscore.app.model.ProFeatures.GOAL_EDITING) {
            showMorningDialog = true
        }
    }

    // 아침 기상 시(오전 5시~11시59분) 아직 브리핑 팝업을 확인하지 않은 경우 다이얼로그 자동 표시 (새벽 0~4시 심야 미표시)
    LaunchedEffect(dailyGoal, yesterdaySummary) {
        val currentGoal = dailyGoal
        val summary = yesterdaySummary
        val currentHour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        // 설치 첫날처럼 어제 기록이 없으면 빈 브리핑을 띄우지 않습니다 (목표는 자동 지정).
        if (com.digitscore.app.model.ProFeatures.GOAL_EDITING && currentGoal != null && currentHour in 5..11 &&
            com.digitscore.app.data.DailyGoalStore.hasYesterdayBaseline(summary)
        ) {
            val isCompleted = com.digitscore.app.data.DailyGoalStore.isBriefingCompleted(context)
            if (!isCompleted && !currentGoal.isDismissed) {
                showMorningDialog = true
            }
        }
    }

    // 팝업 즉각 반응성을 위해 dailyGoal 또는 yesterdaySummary가 비어있다면 즉시 로드
    LaunchedEffect(Unit) {
        if (dailyGoal == null || yesterdaySummary == null) {
            withContext(Dispatchers.IO) {
                val (ySummary, goal) = com.digitscore.app.data.DailyGoalStore.generateOrGetGoal(
                    context, db, com.digitscore.app.data.DailyGoalStore.getLogicalDateString()
                )
                com.digitscore.app.data.ScoreRepository.updateYesterdaySummary(ySummary)
                com.digitscore.app.data.ScoreRepository.updateDailyGoal(goal)
            }
        }
    }


    // 서비스의 첫 계산 전에는 기본 75점 대신 마지막으로 저장된 점수를 보여줍니다.
    val lastSavedScore = remember { com.digitscore.app.widget.WidgetSnapshotStore.read(context)?.score }
    val currentScore = rollingScoreDetail?.finalScore ?: lastSavedScore
        ?: com.digitscore.app.engine.CumulativeScoreConfig.CURRENT.initialScore.toInt()
    val grade = ScoreTier.fromScore(currentScore)

    // 쉬는 동안 오른 P: 화면을 다시 켠 뒤 첫 진입에 한 번만 보여 줍니다.
    val restGain = remember(rollingSamples, currentScore) {
        com.digitscore.app.data.RestGainNotice.latest(
            rollingSamples, rollingScoreDetail?.exactScore ?: currentScore.toDouble(), System.currentTimeMillis()
        )
    }
    val restGainPrefs = remember { context.getSharedPreferences("dashboard_notices", android.content.Context.MODE_PRIVATE) }
    val restGainPoints = remember(restGain?.restStartMillis) {
        restGain?.takeIf { restGainPrefs.getLong("rest_gain_shown_start", 0L) != it.restStartMillis }?.points
    }
    LaunchedEffect(restGain?.restStartMillis) {
        restGain?.let { restGainPrefs.edit().putLong("rest_gain_shown_start", it.restStartMillis).apply() }
    }

    // 평소 이 시간 비교: 최근 14일 같은 시각 지수 중간값 (표본 7일 미만이면 null)
    val usualDiff by produceState<Int?>(initialValue = null, currentScore) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val now = System.currentTimeMillis()
                com.digitscore.app.data.UsualScoreComparison.difference(
                    db.coreIndexSampleDao().getSince(now - 15 * 24 * 3_600_000L),
                    rollingScoreDetail?.exactScore ?: currentScore.toDouble(),
                    now
                )
            }.getOrNull()
        }
    }

    // 다른 사용자 평균(참여 중이고 평균표가 있을 때만): 같은 요일 유형·같은 시간대 평균과 비교
    val benchmarkTable = com.digitscore.app.ui.components.rememberBenchmarkTable()
    val benchmarkDiff = remember(benchmarkTable, currentScore, rollingScoreDetail?.exactScore) {
        val now = java.time.ZonedDateTime.now()
        com.digitscore.app.data.benchmark.BenchmarkComparison.scoreDifference(
            benchmarkTable,
            com.digitscore.app.data.benchmark.DayType.of(now.toLocalDate()),
            now.hour,
            rollingScoreDetail?.exactScore ?: currentScore.toDouble()
        )
    }

    // 최근 24시간 지수 변화의 원인별 분해 (엔진이 남긴 시간별 감점·회복을 더함, 비례 배분 없음)
    val indexBreakdown by produceState(
        initialValue = com.digitscore.app.data.CoreIndexBreakdown.EMPTY,
        currentScore, unlockCount, appsUsage
    ) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val end = System.currentTimeMillis()
                val startHour = com.digitscore.app.data.statisticHour(end) - 23 * com.digitscore.app.data.STAT_HOUR
                val managed = appsUsage
                    .filter { it.categoryType.canonical == com.digitscore.app.model.AppCategoryType.DISTRACTING }
                    .map { it.packageName }.toSet()
                com.digitscore.app.data.CoreIndexBreakdown.from(
                    db.statisticsDao().impactsBetween(startHour, end + com.digitscore.app.data.STAT_HOUR)
                ) { it in managed }
            }.getOrDefault(com.digitscore.app.data.CoreIndexBreakdown.EMPTY)
        }
    }

    val timeRules = remember { com.digitscore.app.data.TimeRuleStore.getRules(context) }
    var currentTime by remember { mutableStateOf(java.time.LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60_000L)
            currentTime = java.time.LocalDateTime.now()
        }
    }
    val activeTimeRule = remember(timeRules, currentTime.minute, currentTime.hour, currentTime.dayOfWeek) {
        com.digitscore.app.engine.TimeRuleEngine.getActiveRule(timeRules, currentTime)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.app_name),
                        fontWeight = FontWeight.Bold,
                        fontSize = DigitsTextSize.headline
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                ),
                actions = {
                    val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(0.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        com.digitscore.app.ui.components.LabeledTopAction(
                            icon = Icons.Rounded.Notifications,
                            label = if (isEn) "Inbox" else "알림",
                            contentDescription = if (isEn) {
                                if (inboxState.hasNews) "Inbox, new" else "Inbox"
                            } else {
                                if (inboxState.hasNews) "알림함, 새 소식 있음" else "알림함"
                            },
                            onClick = { showInbox = true },
                            dot = inboxState.hasNews
                        )
                        com.digitscore.app.ui.components.LabeledTopAction(
                            icon = Icons.AutoMirrored.Rounded.TrendingUp,
                            label = if (isEn) "Stats" else "통계",
                            contentDescription = if (isEn) "Statistics" else "상세 통계",
                            onClick = onNavigateToStatistics
                        )
                        if (com.digitscore.app.model.ProFeatures.GOAL_EDITING) {
                            com.digitscore.app.ui.components.LabeledTopAction(
                                icon = Icons.Rounded.Flag,
                                label = if (isEn) "Goals" else "목표",
                                contentDescription = if (isEn) "Today's goals" else "오늘의 목표",
                                onClick = { showEditGoalsFromTopBar = true }
                            )
                        }
                        com.digitscore.app.ui.components.LabeledTopAction(
                            icon = Icons.Rounded.Apps,
                            label = if (isEn) "Apps" else "앱",
                            contentDescription = if (isEn) "App usage & grades" else "앱별 사용량 및 등급",
                            onClick = onNavigateToAppSettings
                        )
                        com.digitscore.app.ui.components.LabeledTopAction(
                            icon = Icons.Rounded.Tune,
                            label = if (isEn) "Settings" else "설정",
                            contentDescription = if (isEn) "Settings" else "환경설정",
                            onClick = onNavigateToPresetSettings
                        )
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        ResponsiveContent(modifier = Modifier.padding(paddingValues)) {
          BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            // 첫 화면: 지수 1/2 · 그래프 1/4 · 목표 1/4. 위로 밀면 지수·그래프가 위 1/4로 작아지고 아래에 자세한 내용.
            val pageHeight = maxHeight
            val homeListState = androidx.compose.foundation.lazy.rememberLazyListState()
            val pagePx = with(androidx.compose.ui.platform.LocalDensity.current) { pageHeight.toPx() }
            val listSpacingPx = with(androidx.compose.ui.platform.LocalDensity.current) { 8.dp.toPx() }
            val listPaddingPx = with(androidx.compose.ui.platform.LocalDensity.current) { 16.dp.toPx() }
            // 첫 화면이 다 지나가고 작은 머리줄이 맨 위에 붙는 위치(첫 화면 높이 + 항목 간격)
            val collapsedOffsetPx = (pagePx + listSpacingPx).toInt()
            val pageIndex = (if (activeTimeRule != null) 1 else 0) + (if (trackingProblem != TrackingProblem.NONE) 1 else 0)
            val morphAnchors = remember { HomeMorphAnchors() }
            // 최근 24시간 그래프를 옆으로 넘긴 정도. 처음 화면과 머리줄 작은 그래프가 같이 씁니다(0 = 가장 최근).
            val chartScroll = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
            // 등급이 오른 순간에만 게이지를 0부터 다시 채웁니다.
            val celebrate = remember(grade) {
                val tierPrefs = context.getSharedPreferences("dashboard_notices", android.content.Context.MODE_PRIVATE)
                val last = tierPrefs.getInt("last_seen_tier", -1)
                tierPrefs.edit().putInt("last_seen_tier", grade.ordinal).apply()
                last != -1 && grade.ordinal < last
            }
            val collapse by remember(pageIndex, collapsedOffsetPx) {
                derivedStateOf {
                    when {
                        homeListState.firstVisibleItemIndex > pageIndex -> 1f
                        homeListState.firstVisibleItemIndex < pageIndex -> 0f
                        else -> (homeListState.firstVisibleItemScrollOffset.toFloat() / collapsedOffsetPx.coerceAtLeast(1)).coerceIn(0f, 1f)
                    }
                }
            }
            // 손을 뗐을 때 중간에 걸쳐 있으면 처음 화면이나 펼친 화면 중 가까운 쪽으로 맞춥니다.
            // 첫 화면 기준 위치(0 = 처음, collapsedOffsetPx = 펼침). 끌기 시작한 곳과 비교해 방향을 정합니다.
            fun homePosition(): Int = when {
                homeListState.firstVisibleItemIndex < pageIndex -> 0
                homeListState.firstVisibleItemIndex == pageIndex -> homeListState.firstVisibleItemScrollOffset
                else -> collapsedOffsetPx
            }
            var scrollStartPosition by remember { mutableStateOf(0) }
            LaunchedEffect(homeListState.isScrollInProgress) {
                if (homeListState.isScrollInProgress) {
                    scrollStartPosition = homePosition()
                } else if (homeListState.firstVisibleItemIndex == pageIndex) {
                    val offset = homeListState.firstVisibleItemScrollOffset
                    if (offset in 1 until collapsedOffsetPx) {
                        // 조금만 움직였으면 원래 상태로, 충분히 움직였으면 움직인 쪽 상태로
                        val moved = offset - scrollStartPosition
                        val threshold = collapsedOffsetPx * 0.15f
                        val toCollapsed = when {
                            moved > threshold -> true
                            moved < -threshold -> false
                            else -> scrollStartPosition >= collapsedOffsetPx / 2
                        }
                        homeSnapTo(homeListState, pageIndex, collapsedOffsetPx, toCollapsed)
                    }
                }
            }
            val homeScope = rememberCoroutineScope()
            // 첫 화면 안에서 튕기면 두 상태(처음 · 펼침) 중 하나에 멈춥니다. 펼침을 지나쳐 자세한 내용 첫 줄이 가려지지 않게.
            val homeSnap = remember(pageIndex, collapsedOffsetPx) {
                object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                    override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                        val inFirstPage = homeListState.firstVisibleItemIndex == pageIndex &&
                            homeListState.firstVisibleItemScrollOffset < collapsedOffsetPx
                        if (!inFirstPage || available.y == 0f) return androidx.compose.ui.unit.Velocity.Zero
                        // 손가락을 위로 튕기면 목록 기준 속도가 음수입니다(내용이 위로 감).
                        homeSnapTo(homeListState, pageIndex, collapsedOffsetPx, collapsed = available.y < 0f)
                        return available
                    }
                }
            }
            Box(modifier = Modifier.fillMaxSize().nestedScroll(homeSnap)) {
            LazyColumn(
                state = homeListState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 0. 활성 시간대 규칙 안내 줄
                if (activeTimeRule != null) {
                    item {
                        val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = DigitsShape.xs,
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.HourglassBottom,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp),
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = "${activeTimeRule.displayName(isEn)} · ${if (isEn) "Lighting" else "신호등"} ${activeTimeRule.lightingMinutes}min",
                                        fontSize = DigitsTextSize.caption,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

                // 측정이 멈췄을 때만 보이는 안내(권한 꺼짐·서비스 중단)
                if (trackingProblem != TrackingProblem.NONE) {
                    item(key = "tracking_status") {
                        TrackingStatusBanner(trackingProblem)
                    }
                }

                // 첫 화면 한 장 (화면 높이에 맞춤)
                item(key = "home_first_page") {
                    HomeFirstPage(
                        height = pageHeight,
                        score = currentScore,
                        grade = grade,
                        rollingScore = rollingScoreDetail,
                        usualDiff = usualDiff,
                        benchmarkDiff = benchmarkDiff,
                        benchmarkTable = benchmarkTable,
                        restGainPoints = restGainPoints,
                        progress = { collapse },
                        anchors = morphAnchors,
                        chartScroll = chartScroll,
                        onScoreDetailClick = { showScoreDetailModal = true },
                        onTrendDetailClick = onNavigateToStatistics,
                        goals = {
                            ThreeGoalsDashboardCard(
                                currentScore = currentScore,
                                guidance = guidance,
                                dailyGoal = dailyGoal,
                                unlockCount = unlockCount,
                                appsUsage = appsUsage,
                                rewardState = rewardState,
                                onUnlockClick = { showUnlockModal = true },
                                rings = true,
                                modifier = Modifier.fillMaxSize()
                            )
                        },
                        onSwipeHintClick = { homeScope.launch { homeSnapTo(homeListState, pageIndex, collapsedOffsetPx, collapsed = true) } }
                    )
                }

                // 위로 밀면 위 1/4에 붙는 작은 지수·그래프 자리. 그림은 위에 겹친 HomeMorphLayer가 그리고,
                // 여기는 누르기·끌기만 받습니다(목록의 일부라 끌어 내리면 그대로 처음 화면으로).
                stickyHeader(key = "home_compact") {
                    val isEnHeader = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
                    // 겹친 층의 머리줄과 같은 배치: 왼쪽 작은 게이지(누르면 지수 상세) · 오른쪽 작은 그래프(옆으로 넘기기, 누르면 통계).
                    // 머리줄 어디서든 위아래로 끌면 목록이 움직이고, 아래로 끌어 놓으면 처음 화면으로 돌아갑니다.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(pageHeight * 0.25f)
                            .draggable(
                                state = rememberDraggableState { delta -> homeListState.dispatchRawDelta(-delta) },
                                orientation = androidx.compose.foundation.gestures.Orientation.Vertical,
                                onDragStopped = {
                                    homeSnapTo(homeListState, pageIndex, collapsedOffsetPx, collapsed = homePosition() >= collapsedOffsetPx * 0.85f)
                                }
                            )
                            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .aspectRatio(1f)
                                .semantics {
                                    contentDescription = if (isEnHeader) "Core Index $currentScore" else "코어 지수 $currentScore"
                                }
                                .tapWithoutDrag { showScoreDetailModal = true }
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .semantics { contentDescription = if (isEnHeader) "Last 24 hours" else "최근 24시간" }
                                .homeChartGestures(chartScroll, onTap = onNavigateToStatistics)
                        )
                    }
                }

                // ---- 위로 밀면 보이는 자세한 내용 ----
                item(key = "home_advice") {
                    HomeAdviceLine(guidance = guidance, onClick = { showScoreDetailModal = true })
                }

                // 지수를 움직인 것: 앱 사용 · 잠금 해제 · 쉼 (±P). 누르면 각 상세 창.
                item(key = "home_breakdown") {
                    ScoreStatsRow(
                        breakdown = indexBreakdown,
                        longestRest = remember(rollingSamples) {
                            val now = System.currentTimeMillis()
                            // 오늘(05:00 이후) 기준: 밤잠이 '가장 긴 쉼'을 차지하지 않도록 합니다.
                            com.digitscore.app.data.LongestRest.find(rollingSamples, com.digitscore.app.data.LongestRest.todayStartMillis(now), now)
                        },
                        screenTimeMillis = rollingUsageSummary.totalScreenTimeMillis,
                        unlockCount = unlockCount,
                        distractingMillis = rollingUsageSummary.managedTimeMillis,
                        onScreenTimeClick = { showScreenTimeModal = true },
                        onUnlockClick = { showUnlockModal = true },
                        onDistractingClick = { showDistractingModal = true },
                        onRestClick = { showScoreDetailModal = true }
                    )
                }

                // 평균과 비교 (참여 중일 때만, 5명 전에는 추정 평균)
                benchmarkTable?.let { table ->
                    item(key = "home_benchmark") {
                        HomeBenchmarkCard(
                            table = table,
                            managedMinutes = rollingUsageSummary.managedTimeMillis / 60_000.0,
                            unlocks = unlockCount
                        )
                    }
                }

                // 연속 일수 · 도장 · 연속 기록 단계
                item(key = "home_streak") {
                    val personalBest = remember(rewardState) { com.digitscore.app.data.DailyGoalStore.getPersonalBest(context) }
                    StreakRewardRow(
                        reward = rewardState,
                        best = personalBest,
                        isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        shape = DigitsShape.lg,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    )
                }

                item {
                    InitialScoreNotice(refreshKey = currentScore)
                }

                item {
                    TopAppsGradeCheckCard(onOpenAppSettings = { onNavigateToAppSettings() })
                }

                item {
                    HabitReviewCard(
                        score = currentScore,
                        apps = appsUsage,
                        dailyGoal = dailyGoal,
                        yesterdaySummary = yesterdaySummary
                    )
                }

                // 펼친 화면에서 마지막 내용까지 위 1/4(작은 지수·그래프) 아래로 올라오게 하는 여백
                item {
                    Spacer(modifier = Modifier.height(pageHeight * 0.75f))
                }
            }
            // 처음 화면의 게이지·그래프가 위 1/4 머리줄로 줄어들며 이어지는 층. 누르기는 받지 않아 아래 목록이 그대로 받습니다.
            HomeMorphLayer(
                anchors = morphAnchors,
                progress = { collapse },
                firstPageTop = {
                    homeListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "home_first_page" }?.offset?.toFloat()
                        ?: -collapsedOffsetPx.toFloat()
                },
                listPaddingPx = listPaddingPx,
                bandHeightPx = pagePx * 0.25f,
                collapsedOffsetPx = collapsedOffsetPx.toFloat(),
                score = currentScore,
                grade = grade,
                celebrate = celebrate,
                samples = rollingSamples,
                goalScore = dailyGoal?.scoreTarget ?: 70,
                benchmarkTable = benchmarkTable,
                chartScroll = { chartScroll.floatValue }
            )
            }

          }
        }
    }

    // ==========================================
    // 세부 항목 모달 / 다이얼로그들
    // ==========================================

    // 1. 점수 산출 상세 내역 다이얼로그
    if (showScoreDetailModal) {
        RollingScoreDetailDialog(
            rollingScore = rollingScoreDetail,
            onDismiss = { showScoreDetailModal = false },
            onNavigateToStatistics = {
                showScoreDetailModal = false
                onNavigateToStatistics()
            }
        )
    }

    // 2. 화면 사용 시간 세부 통계 다이얼로그
    if (showScreenTimeModal) {
        ScreenTimeDetailDialog(
            totalScreenMillis = rollingUsageSummary.totalScreenTimeMillis,
            managedMillis = rollingUsageSummary.managedTimeMillis,
            growthMillis = rollingUsageSummary.growthTimeMillis,
            appsUsage = appsUsage,
            onDismiss = { showScreenTimeModal = false },
            onNavigateToStatistics = {
                showScreenTimeModal = false
                onNavigateToStatistics()
            },
            onSelectApp = { app ->
                showScreenTimeModal = false
                selectedAppDetail = app
            }
        )
    }

    // 3. 잠금 해제 횟수 세부 통계 다이얼로그
    if (showUnlockModal) {
        UnlockDetailDialog(
            unlockCount = unlockCount,
            onDismiss = { showUnlockModal = false },
            onNavigateToPresetSettings = {
                showUnlockModal = false
                onNavigateToPresetSettings()
            }
        )
    }

    // 4. 관리 앱 세부 분석 다이얼로그
    if (showDistractingModal) {
        DistractingDetailDialog(
            distractingMillis = rollingUsageSummary.managedTimeMillis,
            appsUsage = appsUsage.filter { it.categoryType.isPenalty },
            onDismiss = { showDistractingModal = false },
            onNavigateToAppSettings = {
                showDistractingModal = false
                onNavigateToAppSettings()
            },
            onSelectApp = { app ->
                showDistractingModal = false
                selectedAppDetail = app
            }
        )
    }

    // 5. 오늘 사용된 전체 앱 목록 다이얼로그
    if (showAllAppsModal) {
        AllAppsUsageDialog(
            appsUsage = appsUsage,
            onDismiss = { showAllAppsModal = false },
            onSelectApp = { app ->
                showAllAppsModal = false
                selectedAppDetail = app
            }
        )
    }

    // 6. 개별 앱 상세 & 카테고리 즉시 변경 다이얼로그
    selectedAppDetail?.let { app ->
        AppDetailDialog(
            appUsage = app,
            onDismiss = { selectedAppDetail = null },
            onGradeChanged = { newGrade ->
                scope.launch(Dispatchers.IO) {
                    // 등급(DB)과 공부 앱 목록을 함께 갱신하고, 추적 중일 때만 재계산합니다.
                    com.digitscore.app.data.AppGradeStore.apply(context, app.packageName, app.appName, newGrade)
                }
                selectedAppDetail = null
            }
        )
    }

    if (showGuidanceModal && guidance != null) {
        GuidanceDetailDialog(
            guidance = requireNotNull(guidance),
            onDismiss = { showGuidanceModal = false },
            onNavigateToStatistics = {
                showGuidanceModal = false
                onNavigateToStatistics()
            }
        )
    }

    whatsNew?.let { note ->
        if (!showMorningDialog) {
            val english = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
            com.digitscore.app.ui.settings.WhatsNewDialog(
                note = note,
                english = english,
                onMore = {
                    com.digitscore.app.data.release.WhatsNewStore.markSeen(context, com.digitscore.app.BuildConfig.VERSION_NAME)
                    whatsNew = null
                    showHistoryFromWhatsNew = true
                },
                onDismiss = {
                    com.digitscore.app.data.release.WhatsNewStore.markSeen(context, com.digitscore.app.BuildConfig.VERSION_NAME)
                    whatsNew = null
                }
            )
        }
    }
    if (showInbox) {
        com.digitscore.app.ui.inbox.InboxDialog(
            issues = inboxState.issues,
            suggestions = inboxState.suggestions,
            notificationTip = inboxState.notificationTip,
            onOpenNotificationStats = {
                showInbox = false
                onNavigateToNotificationStatistics()
            },
            onDismiss = { showInbox = false },
            onOpenWeeklyReport = {
                showInbox = false
                context.startActivity(
                    android.content.Intent(context, com.digitscore.app.ui.MainActivity::class.java)
                        .putExtra(com.digitscore.app.ui.MainActivity.EXTRA_SHOW_WEEKLY_REPORT, true)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP)
                )
            }
        )
    }
    if (showHistoryFromWhatsNew) {
        com.digitscore.app.ui.settings.UpdateHistoryDialog(onDismiss = { showHistoryFromWhatsNew = false })
    }

    // 등급 고정 안내(바꿔 둔 등급이 있던 사용자에게 한 번). 다른 안내와 겹치지 않게 그 뒤에 띄웁니다.
    GradeLockNotice(
        enabled = whatsNew == null && !showHistoryFromWhatsNew && !showMorningDialog,
        onOpenAppSettings = { onNavigateToAppSettings() }
    )

    // 화면 신호등·다른 사용자 평균을 하루 하나까지 권합니다(설정 안쪽이라 찾기 어려움).
    FeatureInviteNotice(enabled = whatsNew == null && !showHistoryFromWhatsNew && !showMorningDialog)

    if (showMorningDialog && dailyGoal != null && yesterdaySummary != null) {
        MorningBriefingDialog(
            yesterdaySummary = requireNotNull(yesterdaySummary),
            yesterdayGoalResult = yesterdayGoalResult,
            dailyGoal = requireNotNull(dailyGoal),
            rewardState = rewardState,
            onAcceptGoals = { scoreTarget, targetPkg, targetAppName, appLimitMins, unlockLimit ->
                scope.launch {
                    com.digitscore.app.data.DailyGoalStore.setCustomGoal(
                        context, scoreTarget, targetPkg, targetAppName, appLimitMins, unlockLimit
                    )
                    com.digitscore.app.data.CumulativeScoreStore.confirmWake(db, System.currentTimeMillis())
                    TrackerForegroundService.refreshNotification(context)
                    com.digitscore.app.notification.ScoreNotificationManager.cancelMorningBriefingNotification(context)
                }
                showMorningDialog = false
                onMorningBriefingHandled()
            },
            onSkipGoal = {
                scope.launch {
                    com.digitscore.app.data.DailyGoalStore.markBriefingCompleted(context)
                    com.digitscore.app.data.CumulativeScoreStore.confirmWake(db, System.currentTimeMillis())
                    TrackerForegroundService.refreshNotification(context)
                    com.digitscore.app.notification.ScoreNotificationManager.cancelMorningBriefingNotification(context)
                }
                showMorningDialog = false
                onMorningBriefingHandled()
            },
            onDismiss = {
                scope.launch {
                    com.digitscore.app.data.DailyGoalStore.markBriefingCompleted(context)
                    com.digitscore.app.notification.ScoreNotificationManager.cancelMorningBriefingNotification(context)
                }
                showMorningDialog = false
                onMorningBriefingHandled()
            }
        )
    }

    if (showEditGoalsFromTopBar) {
        EditThreeGoalsDialog(
            currentGoal = dailyGoal ?: com.digitscore.app.model.DailyGoal(dateString = com.digitscore.app.data.DailyGoalStore.getLogicalDateString()),
            appsUsage = appsUsage,
            currentScore = currentScore,
            todayUnlocks = unlockCount,
            onDismiss = { showEditGoalsFromTopBar = false },
            onSave = { score, pkg, name, limit, unlocks ->
                com.digitscore.app.data.DailyGoalStore.setCustomGoal(context, score, pkg, name, limit, unlocks)
                com.digitscore.app.service.TrackerForegroundService.refreshNotification(context)
                showEditGoalsFromTopBar = false
            }
        )
    }
}

@Composable
private fun ThreeGoalsDashboardCard(
    currentScore: Int,
    guidance: CoreIndexGuidance?,
    dailyGoal: com.digitscore.app.model.DailyGoal?,
    unlockCount: Int,
    appsUsage: List<AppUsage> = emptyList(),
    rewardState: com.digitscore.app.model.GoalRewardState = com.digitscore.app.model.GoalRewardState(),
    onUnlockClick: () -> Unit = {},
    /** 첫 화면 아래 1/4: 칩 대신 링 3개로 보여 줍니다. */
    rings: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
    var showDetailDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showGoalHelp by remember { mutableStateOf(false) }
    var goalDetail by remember { mutableStateOf<GoalKind?>(null) }

    // 1. 지수 방어선 (하루 종일 고정된 절대 타겟 점수)
    val targetScore = dailyGoal?.scoreTarget ?: 70
    val pointsNeeded = (targetScore - currentScore).coerceAtLeast(0)
    val isAchieved = currentScore >= targetScore

    // 2. 관리 앱 제한 목표 (앱 1개 또는 관리 앱 전체)
    val isAllManaged = dailyGoal?.isAllManagedApps == true
    val targetAppName = if (isAllManaged) (if (isEn) "All managed apps" else "관리 앱 전체") else dailyGoal?.targetAppName?.ifBlank { null }
    val appLimit = dailyGoal?.appLimitMinutes ?: 30
    val appMins = dailyGoal?.currentAppUsageMinutes ?: 0
    val appRatio = if (appLimit > 0) (appMins.toFloat() / appLimit.toFloat()) else 0f
    val isAppExceeded = appMins > appLimit

    // 3. 잠금 해제 횟수 제한 목표
    val unlockLimit = dailyGoal?.unlockLimitTarget ?: 100
    val unlockRatio = (unlockCount.toFloat() / unlockLimit.toFloat())
    val isUnlockExceeded = unlockCount > unlockLimit

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(if (rings) Modifier else Modifier.clickable { showDetailDialog = true }),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = DigitsShape.lg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (rings) Modifier.fillMaxHeight() else Modifier)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // 헤더: 홈 카드와 같은 제목 줄 (제목 · ? · 상세)
            HomeSectionTitle(
                title = if (rings && rewardState.currentStreak > 0) {
                    if (isEn) "Today's goals · ${rewardState.currentStreak}d streak" else "오늘의 목표 · ${rewardState.currentStreak}일 연속"
                } else if (isEn) "Today's goals" else "오늘의 목표",
                onDetailClick = { showDetailDialog = true },
                isEn = isEn,
                onHelpClick = { showGoalHelp = true },
                helpDescription = if (isEn) "About today's goals" else "오늘의 목표 안내"
            )

            if (rings) {
                val noAppTarget = dailyGoal != null && !isAllManaged && dailyGoal.targetPackageName == null
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GoalRing(
                        progress = (currentScore.toFloat() / targetScore.coerceAtLeast(1)).coerceIn(0f, 1f),
                        color = if (isAchieved) ScoreGreen else ScoreOrange,
                        value = currentScore.toString(),
                        label = if (isEn) "Goal\n${targetScore}P" else "목표 지수\n${targetScore}P",
                        description = if (isEn) "Core Index $currentScore of goal $targetScore" else "코어 지수 $currentScore, 목표 $targetScore",
                        onClick = { goalDetail = GoalKind.SCORE },
                        modifier = Modifier.weight(1f)
                    )
                    GoalRing(
                        progress = if (noAppTarget) 0f else appRatio.coerceIn(0f, 1f),
                        color = com.digitscore.app.ui.theme.GoalRingStyle.color(appMins.toDouble(), appLimit.toDouble()),
                        value = if (noAppTarget) "—" else appMins.toString(),
                        label = (if (isAllManaged) (if (isEn) "Managed" else "관리 앱") else (targetAppName ?: if (isEn) "App" else "앱")) + "\n/${appLimit}min",
                        description = if (isEn) "Managed apps $appMins of $appLimit minutes" else "관리 앱 ${appMins}분, 제한 ${appLimit}분",
                        onClick = { goalDetail = GoalKind.APP },
                        modifier = Modifier.weight(1f)
                    )
                    GoalRing(
                        progress = unlockRatio.coerceIn(0f, 1f),
                        color = com.digitscore.app.ui.theme.GoalRingStyle.color(unlockCount.toDouble(), unlockLimit.toDouble()),
                        value = unlockCount.toString(),
                        label = (if (isEn) "Unlocks\n/" else "잠금 해제\n/") + unlockLimit,
                        description = if (isEn) "Unlocks $unlockCount of $unlockLimit" else "잠금 해제 ${unlockCount}회, 제한 ${unlockLimit}회",
                        onClick = { goalDetail = GoalKind.UNLOCK },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else
            // 한 줄로 된 3칸 가로 요약 그리드 (Row)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1칸 (코어 지수): Shield ${currentScore}/${targetScore}P + 달성 시 체크 아이콘 (미달 시 주황색 텍스트)
                Surface(
                    onClick = { goalDetail = GoalKind.SCORE },
                    shape = DigitsShape.sm,
                    color = MaterialTheme.colorScheme.tile,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        val tint = if (isAchieved) ScoreGreenText else ScoreOrangeText
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = tint
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "${currentScore}/${targetScore}P",
                            fontSize = DigitsTextSize.caption,
                            fontWeight = FontWeight.Bold,
                            color = tint,
                            maxLines = 1,
                            softWrap = false
                        )
                        com.digitscore.app.ui.components.GoalStatusMark(achieved = isAchieved, exceeded = false, tint = tint)
                    }
                }

                // 2칸 (관리할 앱): PhoneAndroid ${targetAppName ?: (if (isEn) "App" else "앱")} ${appMins}/${appLimit}m + 달성 시 체크·초과 시 느낌표 아이콘
                Surface(
                    onClick = { goalDetail = GoalKind.APP },
                    shape = DigitsShape.sm,
                    color = MaterialTheme.colorScheme.tile,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        val appLabel = targetAppName ?: (if (isEn) "App" else "앱")
                        // 앱 1개 방식인데 대상 앱을 고르지 않았으면 0분 진행 대신 "앱 선택"을 보여 줍니다.
                        val noAppTarget = dailyGoal != null && !isAllManaged && dailyGoal.targetPackageName == null
                        val tint = if (noAppTarget) MaterialTheme.colorScheme.outline
                            else if (isAppExceeded) ScoreRedText else if (appRatio >= 0.8f) ScoreYellowText else ScoreGreenText
                        Icon(
                            imageVector = Icons.Rounded.PhoneAndroid,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = tint
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        val goalText = if (noAppTarget) androidx.compose.ui.text.AnnotatedString(
                            if (!com.digitscore.app.model.ProFeatures.GOAL_EDITING) "—" else if (isEn) "Pick app" else "앱 선택")
                            else com.digitscore.app.i18n.formatGoalMinutesSmallUnit(appMins, appLimit)
                        com.digitscore.app.i18n.Text(
                            text = goalText,
                            fontSize = DigitsTextSize.caption,
                            fontWeight = FontWeight.Bold,
                            color = tint,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (!noAppTarget) {
                            com.digitscore.app.ui.components.GoalStatusMark(achieved = !isAppExceeded && appMins > 0, exceeded = isAppExceeded, tint = tint)
                        }
                    }
                }

                // 3칸 (잠금 해제): LockOpen ${unlockCount}/${unlockLimit}회 + 달성 시 체크 아이콘
                Surface(
                    onClick = { goalDetail = GoalKind.UNLOCK },
                    shape = DigitsShape.sm,
                    color = MaterialTheme.colorScheme.tile,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        val tint = if (isUnlockExceeded) ScoreRedText else if (unlockRatio >= 0.8f) ScoreYellowText else ScoreGreenText
                        Icon(
                            imageVector = Icons.Rounded.LockOpen,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = tint
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "${unlockCount}/${unlockLimit}${com.digitscore.app.i18n.countUnit()}",
                            fontSize = DigitsTextSize.caption,
                            fontWeight = FontWeight.Bold,
                            color = tint,
                            maxLines = 1,
                            softWrap = false
                        )
                        com.digitscore.app.ui.components.GoalStatusMark(achieved = !isUnlockExceeded, exceeded = isUnlockExceeded, tint = tint)
                    }
                }
            }
        }
    }

    if (showDetailDialog) {
        ThreeGoalsDetailDialog(
            currentScore = currentScore,
            targetScore = targetScore,
            pointsNeeded = pointsNeeded,
            isAchieved = isAchieved,
            targetAppName = targetAppName,
            appLimit = appLimit,
            appMins = appMins,
            appRatio = appRatio,
            isAppExceeded = isAppExceeded,
            unlockCount = unlockCount,
            unlockLimit = unlockLimit,
            unlockRatio = unlockRatio,
            isUnlockExceeded = isUnlockExceeded,
            rewardState = rewardState,
            onDismiss = { showDetailDialog = false },
            onEditGoals = {
                showDetailDialog = false
                showEditDialog = true
            },
            onGoalClick = { goalDetail = it }
        )
    }

    goalDetail?.let { kind ->
        GoalItemDetailDialog(
            kind = kind,
            currentScore = currentScore,
            targetScore = targetScore,
            appName = targetAppName,
            appPackage = dailyGoal?.targetPackageName?.ifBlank { null },
            appMins = appMins,
            appLimit = appLimit,
            unlockCount = unlockCount,
            unlockLimit = unlockLimit,
            onDismiss = { goalDetail = null },
            onOpenUnlockAnalysis = {
                goalDetail = null
                showDetailDialog = false
                onUnlockClick()
            }
        )
    }

    if (showEditDialog) {
        EditThreeGoalsDialog(
            currentGoal = dailyGoal ?: com.digitscore.app.model.DailyGoal(dateString = com.digitscore.app.data.DailyGoalStore.getLogicalDateString()),
            appsUsage = appsUsage,
            currentScore = currentScore,
            todayUnlocks = unlockCount,
            onDismiss = { showEditDialog = false },
            onSave = { score, pkg, name, limit, unlocks ->
                com.digitscore.app.data.DailyGoalStore.setCustomGoal(context, score, pkg, name, limit, unlocks)
                com.digitscore.app.service.TrackerForegroundService.refreshNotification(context)
                showEditDialog = false
            }
        )
    }

    if (showGoalHelp) {
        val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
        AlertDialog(
            onDismissRequest = { showGoalHelp = false },
            title = { Text(if (isEn) "About today's goals" else "오늘의 목표 안내", fontWeight = FontWeight.Bold, fontSize = DigitsTextSize.title) },
            text = {
                Text(
                    if (isEn) {
                        "Three goals are set for you each day (05:00 to 05:00).\n\n" +
                        "• Meet all three for a stamp; 3 stamps give a streak shield.\n" +
                        "• Your streak stage goes up at 7, 14 and 30 days in a row."
                    } else {
                        "매일(05:00~다음 날 05:00) 목표 3가지가 자동으로 정해집니다.\n\n" +
                        "• 3가지를 다 지키면 스탬프, 스탬프 3개면 연속 기록 보호권을 받습니다.\n" +
                        "• 연속 기록 단계는 연속 7·14·30일에 올라갑니다."
                    },
                    fontSize = DigitsTextSize.body,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { showGoalHelp = false }) {
                    Text(if (isEn) "OK" else "확인")
                }
            }
        )
    }
}

@Composable
private fun ThreeGoalsDetailDialog(
    currentScore: Int,
    targetScore: Int,
    pointsNeeded: Int,
    isAchieved: Boolean,
    targetAppName: String?,
    appLimit: Int,
    appMins: Int,
    appRatio: Float,
    isAppExceeded: Boolean,
    unlockCount: Int,
    unlockLimit: Int,
    unlockRatio: Float,
    isUnlockExceeded: Boolean,
    rewardState: com.digitscore.app.model.GoalRewardState,
    onDismiss: () -> Unit,
    onEditGoals: () -> Unit,
    onGoalClick: (GoalKind) -> Unit
) {
    val context = LocalContext.current
    val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
    // 자유권 사용 직후 서비스 갱신(최대 1분)을 기다리지 않고 즉시 반영하고, 남은 시간을 매초 갱신합니다.
    var liveReward by remember(rewardState) { mutableStateOf(rewardState) }
    var freePassNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(liveReward.activeFreePassUntil) {
        while (liveReward.activeFreePassUntil > System.currentTimeMillis()) {
            freePassNow = System.currentTimeMillis()
            delay(1_000L)
        }
        freePassNow = System.currentTimeMillis()
    }
    val freePassActive = liveReward.activeFreePassUntil > freePassNow
    val freePassRemainingMinutes = ((liveReward.activeFreePassUntil - freePassNow).coerceAtLeast(0L) + 59_999L) / 60_000L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = null,
                        tint = if (isAchieved && !isAppExceeded && !isUnlockExceeded) ScoreGreenText else ScoreYellowText,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isEn) "Today's goals" else "오늘의 목표",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 연속 달성 & 퍼펙트 스탬프 현황 바
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.tile, DigitsShape.sm)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (rewardState.currentStreak > 0) {
                            Icon(
                                imageVector = Icons.Rounded.Whatshot,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = ScoreOrangeText
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = if (rewardState.currentStreak > 0) (if (isEn) "${rewardState.currentStreak}-Day Streak" else "${rewardState.currentStreak}일 연속 방어 중")
                            else (if (isEn) "Start your streak today!" else "오늘부터 연속 달성을 시작해 보세요."),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = DigitsTextSize.caption,
                            fontWeight = FontWeight.Bold,
                            color = if (rewardState.currentStreak > 0) ScoreOrangeText else MaterialTheme.colorScheme.outline
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.StarOutline,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = if (isEn) "Stamps ${rewardState.perfectStamps}/3" else "스탬프 ${rewardState.perfectStamps}/3",
                            fontSize = DigitsTextSize.caption,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                // 15분 자유권(Free Pass) 활성화 또는 사용 UI
                if (freePassActive) {
                    Surface(
                        shape = DigitsShape.sm,
                        color = ScoreGreen.copy(alpha = 0.15f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ConfirmationNumber,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = ScoreGreenText
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isEn) "Free Pass Active (${freePassRemainingMinutes}min left) — Zero Load"
                                else "15min 자유권 진행 중 (${freePassRemainingMinutes}min 남음) — 감점 없음",
                                fontSize = DigitsTextSize.caption,
                                fontWeight = FontWeight.Bold,
                                color = ScoreGreenText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                val personalBest = remember(liveReward) { com.digitscore.app.data.DailyGoalStore.getPersonalBest(context) }
                StreakRewardRow(reward = liveReward, best = personalBest, isEn = isEn)

                // --- 목표 1: 코어 지수 점수 ---
                Column(
                    modifier = Modifier.clip(DigitsShape.sm).clickable { onGoalClick(GoalKind.SCORE) },
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isEn) "1. Goal index" else "1. 목표 지수",
                                fontSize = DigitsTextSize.label,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            DetailChevron()
                        }
                        Text(
                            text = if (isEn) {
                                if (pointsNeeded > 0) "${currentScore}P / ${targetScore}P (+${pointsNeeded}P)"
                                else "${currentScore}P / ${targetScore}P (achieved)"
                            } else {
                                if (pointsNeeded > 0) "${currentScore}P / 목표 ${targetScore}P (+${pointsNeeded}P 필요)"
                                else "${currentScore}P / 목표 ${targetScore}P (달성)"
                            },
                            fontSize = DigitsTextSize.label,
                            fontWeight = FontWeight.Medium,
                            color = if (pointsNeeded > 0) ScoreYellowText else ScoreGreenText
                        )
                    }

                    val scoreProgress = (currentScore.toFloat() / 100f).coerceIn(0.02f, 1f)
                    val targetRatio = (targetScore.toFloat() / 100f).coerceIn(0f, 1f)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { scoreProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .align(Alignment.Center),
                            color = if (isAchieved) ScoreGreen else ScoreYellow,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            strokeCap = StrokeCap.Round
                        )
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                        ) {
                            val markerX = maxWidth * targetRatio
                            Box(
                                modifier = Modifier
                                    .offset(x = (markerX - 1.dp).coerceAtLeast(0.dp))
                                    .width(2.dp)
                                    .height(10.dp)
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f), DigitsShape.bar)
                            )
                        }
                    }
                }

                // --- 목표 2: 관리 앱 1개 시간 제한 ---
                Column(
                    modifier = Modifier.clip(DigitsShape.sm).clickable { onGoalClick(GoalKind.APP) },
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val appTitle = if (isEn) "2. App limit" else "2. 관리할 앱 한도"
                        val noneLabel = if (isEn) " (None)" else " (미지정)"
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = appTitle + if (targetAppName != null) " (${targetAppName})" else noneLabel,
                                modifier = Modifier.weight(1f, fill = false),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = DigitsTextSize.label,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            DetailChevron()
                        }
                        Text(
                            text = if (targetAppName != null) {
                                if (isAppExceeded) "${appMins} / ${appLimit}min (+${appMins - appLimit}min)"
                                else "${appMins} / ${appLimit}min (${(appRatio * 100).toInt()}%)"
                            } else {
                                if (isEn) "Select an app" else "앱 선택 필요"
                            },
                            fontSize = DigitsTextSize.label,
                            fontWeight = FontWeight.Medium,
                            color = if (targetAppName == null) MaterialTheme.colorScheme.outline
                            else if (isAppExceeded) ScoreRedText
                            else if (appRatio >= 0.8f) ScoreYellowText
                            else ScoreGreenText
                        )
                    }

                    LinearProgressIndicator(
                        progress = { if (targetAppName != null) appRatio.coerceIn(0.02f, 1f) else 0f },
                        modifier = Modifier.fillMaxWidth().height(6.dp),
                        color = if (isAppExceeded) ScoreRed else if (appRatio >= 0.8f) ScoreYellow else ScoreGreen,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        strokeCap = StrokeCap.Round
                    )
                }

                // --- 목표 3: 잠금 해제 횟수 제한 ---
                Surface(
                    onClick = { onGoalClick(GoalKind.UNLOCK) },
                    shape = DigitsShape.sm,
                    color = Color.Transparent
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isEn) "3. Unlock limit" else "3. 잠금 해제 한도",
                                    fontSize = DigitsTextSize.label,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                DetailChevron()
                            }
                            Text(
                                text = if (isUnlockExceeded) {
                                    "${unlockCount} / ${unlockLimit}${com.digitscore.app.i18n.countUnit()} (+${unlockCount - unlockLimit}${com.digitscore.app.i18n.countUnit()})"
                                } else {
                                    "${unlockCount} / ${unlockLimit}${com.digitscore.app.i18n.countUnit()} (${(unlockRatio * 100).toInt()}%)"
                                },
                                fontSize = DigitsTextSize.label,
                                fontWeight = FontWeight.Medium,
                                color = if (isUnlockExceeded) ScoreRedText else if (unlockRatio >= 0.8f) ScoreYellowText else ScoreGreenText
                            )
                        }

                        LinearProgressIndicator(
                            progress = { unlockRatio.coerceIn(0.02f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = if (isUnlockExceeded) ScoreRed else if (unlockRatio >= 0.8f) ScoreYellow else ScoreGreen,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            strokeCap = StrokeCap.Round
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (com.digitscore.app.model.ProFeatures.GOAL_EDITING) {
                FilledTonalButton(
                    onClick = onEditGoals,
                    shape = DigitsShape.sm
                ) {
                    Text(if (isEn) "Edit Goals" else "목표 수정", fontWeight = FontWeight.Bold, fontSize = DigitsTextSize.label)
                }
            } else {
                TextButton(onClick = onDismiss) { Text(if (isEn) "Close" else "닫기") }
            }
        },
        dismissButton = if (com.digitscore.app.model.ProFeatures.GOAL_EDITING) {
            { TextButton(onClick = onDismiss) { Text(if (isEn) "Close" else "닫기") } }
        } else null
    )
}

/** 목표 설정 다이얼로그에 쓰는 최근 7일(오늘 제외) 기록 */
private data class GoalHistory(val finalScores: List<Int> = emptyList(), val unlocks: List<Int> = emptyList(), val loaded: Boolean = false)

@Composable
private fun EditThreeGoalsDialog(
    currentGoal: com.digitscore.app.model.DailyGoal,
    appsUsage: List<AppUsage>,
    currentScore: Int,
    todayUnlocks: Int,
    onDismiss: () -> Unit,
    onSave: (scoreTarget: Int, targetPkg: String?, targetAppName: String, appLimitMins: Int, unlockLimit: Int) -> Unit
) {
    val context = LocalContext.current
    val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
    var selectedPkg by remember { mutableStateOf(currentGoal.targetPackageName) }
    var selectedAppName by remember { mutableStateOf(currentGoal.targetAppName) }

    // 최근 7일(오늘 제외) 마감 점수·잠금 해제 횟수
    val history by androidx.compose.runtime.produceState(GoalHistory()) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val today = com.digitscore.app.data.DailyGoalStore.getLogicalDateString()
            val rows = com.digitscore.app.data.DigitsDatabase.getInstance(context).scoreDao()
                .getRecentCoreIndexHistories(10).filter { it.dateString < today }.take(7)
            GoalHistory(rows.map { it.finalScore }, rows.map { it.unlockCount }, loaded = true)
        }
    }
    // 고른 앱 또는 관리 앱 전체의 최근 7일(오늘 제외) 하루 사용 시간
    val appHistory by androidx.compose.runtime.produceState<List<Int>?>(null, selectedPkg) {
        val pkg = selectedPkg
        value = if (pkg == null) emptyList() else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val today = java.time.LocalDate.parse(com.digitscore.app.data.DailyGoalStore.getLogicalDateString())
            val db = com.digitscore.app.data.DigitsDatabase.getInstance(context)
            if (pkg == com.digitscore.app.model.DailyGoal.PACKAGE_ALL_MANAGED) {
                val allRows = db.dailyAppUsageDao().getAll()
                    .filter { it.dateString >= today.minusDays(7).toString() && it.dateString < today.toString() && it.categoryLevel >= 3 }
                allRows.groupBy { it.dateString }.values.map { dayList ->
                    dayList.sumOf { (it.usageMillis / 60_000L).toInt() }
                }
            } else {
                db.dailyAppUsageDao()
                    .getForPackageSince(pkg, today.minusDays(7).toString())
                    .filter { it.dateString < today.toString() }
                    .map { (it.usageMillis / 60_000L).toInt() }
            }
        }
    }
    val todayAppMinutes = if (selectedPkg == com.digitscore.app.model.DailyGoal.PACKAGE_ALL_MANAGED) {
        (appsUsage.filter { it.categoryType.canonical == com.digitscore.app.model.AppCategoryType.DISTRACTING }.sumOf { it.usageTimeMillis } / 60_000L).toInt()
    } else {
        ((appsUsage.firstOrNull { it.packageName == selectedPkg }?.usageTimeMillis ?: 0L) / 60_000L).toInt()
    }

    val scoreSpec = remember(history, currentScore) { com.digitscore.app.model.GoalRanges.score(currentScore, history.finalScores) }
    val unlockSpec = remember(history, todayUnlocks) { com.digitscore.app.model.GoalRanges.unlockLimit(todayUnlocks, history.unlocks) }
    val appSpec = remember(appHistory, todayAppMinutes) { com.digitscore.app.model.GoalRanges.appLimit(todayAppMinutes, appHistory ?: emptyList()) }

    var selectedScore by remember { mutableIntStateOf(scoreSpec.initial(currentGoal.scoreTarget)) }
    var selectedUnlockLimit by remember { mutableIntStateOf(unlockSpec.initial(currentGoal.unlockLimitTarget)) }
    var selectedAppLimit by remember { mutableIntStateOf(appSpec.initial(currentGoal.appLimitMinutes)) }
    var scoreTouched by remember { mutableStateOf(false) }
    var unlockTouched by remember { mutableStateOf(false) }
    var appTouched by remember { mutableStateOf(false) }
    // 기록을 읽고 범위가 정해지면 아직 손대지 않은 값만 새 범위에 맞춥니다.
    LaunchedEffect(scoreSpec) { if (!scoreTouched) selectedScore = scoreSpec.initial(currentGoal.scoreTarget) }
    LaunchedEffect(unlockSpec) { if (!unlockTouched) selectedUnlockLimit = unlockSpec.initial(currentGoal.unlockLimitTarget) }
    LaunchedEffect(appSpec, appHistory != null) {
        if (!appTouched && appHistory != null) {
            selectedAppLimit = if (selectedPkg == currentGoal.targetPackageName) appSpec.initial(currentGoal.appLimitMinutes) else appSpec.suggested
        }
    }

    val candidateApps = remember(appsUsage) {
        val list = appsUsage.filter { it.packageName !in UsageStatsHelper.SELF_PACKAGES && it.usageTimeMillis > 60_000L }
            .take(6)
            .map { it.packageName to it.appName }
            .toMutableList()
        if (currentGoal.targetPackageName != null && list.none { it.first == currentGoal.targetPackageName }) {
            list.add(0, currentGoal.targetPackageName to currentGoal.targetAppName)
        }
        list
    }

    var isSeparateWeekdayWeekend by remember {
        mutableStateOf(com.digitscore.app.data.DailyGoalStore.isSeparateWeekdayWeekend(context))
    }
    val isTodayWeekend = remember { com.digitscore.app.data.DailyGoalStore.isWeekend() }
    var editingWeekend by remember { mutableStateOf(isTodayWeekend) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (isEn) "Set today's goals" else "오늘의 목표 설정", fontWeight = FontWeight.Bold, fontSize = DigitsTextSize.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 평일·주말 따로 스위치
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isEn) "Separate weekday / weekend" else "평일·주말 따로",
                            fontWeight = FontWeight.Bold,
                            fontSize = DigitsTextSize.body
                        )
                        Text(
                            text = if (isEn) "Set different goals for weekdays and weekends" else "평일과 주말의 목표를 구분하여 설정합니다.",
                            fontSize = DigitsTextSize.caption,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isSeparateWeekdayWeekend,
                        onCheckedChange = { checked ->
                            isSeparateWeekdayWeekend = checked
                            com.digitscore.app.data.DailyGoalStore.setSeparateWeekdayWeekend(context, checked)
                        }
                    )
                }

                // 스위치를 켜고 꺼도 아래 내용이 움직이지 않도록 평일·주말 칩 자리는 항상 둡니다(꺼지면 비활성).
                run {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            enabled = isSeparateWeekdayWeekend,
                            selected = isSeparateWeekdayWeekend && !editingWeekend,
                            onClick = {
                                if (editingWeekend) {
                                    com.digitscore.app.data.DailyGoalStore.saveWeekendGoalTargets(
                                        context,
                                        com.digitscore.app.model.CustomGoalTargets(selectedScore, selectedPkg, selectedAppName, selectedAppLimit, selectedUnlockLimit)
                                    )
                                    editingWeekend = false
                                    val wd = com.digitscore.app.data.DailyGoalStore.getWeekdayGoalTargets(context)
                                    if (wd != null) {
                                        selectedScore = wd.scoreTarget
                                        selectedPkg = wd.targetPackageName
                                        selectedAppName = wd.targetAppName
                                        selectedAppLimit = wd.appLimitMinutes
                                        selectedUnlockLimit = wd.unlockLimitTarget
                                    }
                                }
                            },
                            label = { Text(if (isEn) "Weekday (Mon-Fri)" else "평일 (월~금)", maxLines = 1, softWrap = false) }
                        )
                        FilterChip(
                            enabled = isSeparateWeekdayWeekend,
                            selected = isSeparateWeekdayWeekend && editingWeekend,
                            onClick = {
                                if (!editingWeekend) {
                                    com.digitscore.app.data.DailyGoalStore.saveWeekdayGoalTargets(
                                        context,
                                        com.digitscore.app.model.CustomGoalTargets(selectedScore, selectedPkg, selectedAppName, selectedAppLimit, selectedUnlockLimit)
                                    )
                                    editingWeekend = true
                                    val we = com.digitscore.app.data.DailyGoalStore.getWeekendGoalTargets(context)
                                    if (we != null) {
                                        selectedScore = we.scoreTarget
                                        selectedPkg = we.targetPackageName
                                        selectedAppName = we.targetAppName
                                        selectedAppLimit = we.appLimitMinutes
                                        selectedUnlockLimit = we.unlockLimitTarget
                                    }
                                }
                            },
                            label = { Text(if (isEn) "Weekend (Sat-Sun)" else "주말 (토~일)", maxLines = 1, softWrap = false) }
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                // 1. 지수 방어선 목표
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (isEn) "1. Goal index" else "1. 목표 지수", fontWeight = FontWeight.Bold, fontSize = DigitsTextSize.body)
                        Text("${selectedScore}P", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = DigitsTextSize.bodyLarge)
                    }
                    GoalRangeSlider(
                        value = selectedScore,
                        spec = scoreSpec,
                        unit = "P",
                        todayLabel = if (isEn) "Now" else "지금",
                        averageLabel = if (isEn) "7-day end" else "7일 마감",
                        onChange = { scoreTouched = true; selectedScore = it }
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                // 2. 관리 앱 1개 선택 & 제한 시간
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (isEn) "2. App limit" else "2. 관리할 앱 한도", fontWeight = FontWeight.Bold, fontSize = DigitsTextSize.body)
                        if (selectedPkg != null) {
                            com.digitscore.app.i18n.Text(
                                com.digitscore.app.i18n.formatMinutesSmallUnit(selectedAppLimit.toLong()),
                                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = DigitsTextSize.bodyLarge
                            )
                        } else {
                            Text(if (isEn) "None" else "선택 안 함", fontSize = DigitsTextSize.label, color = MaterialTheme.colorScheme.outline)
                        }
                    }

                    // 범위 선택: 앱 1개 vs 관리 앱 전체
                    val isAllManaged = selectedPkg == com.digitscore.app.model.DailyGoal.PACKAGE_ALL_MANAGED
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = !isAllManaged,
                            onClick = {
                                if (isAllManaged) {
                                    appTouched = false
                                    selectedPkg = candidateApps.firstOrNull()?.first
                                    selectedAppName = candidateApps.firstOrNull()?.second ?: ""
                                }
                            },
                            label = { Text(if (isEn) "Single app" else "앱 1개", fontSize = DigitsTextSize.caption) }
                        )
                        FilterChip(
                            selected = isAllManaged,
                            onClick = {
                                if (!isAllManaged) {
                                    appTouched = false
                                    selectedPkg = com.digitscore.app.model.DailyGoal.PACKAGE_ALL_MANAGED
                                    selectedAppName = if (isEn) "All managed apps" else "관리 앱 전체"
                                }
                            },
                            label = { Text(if (isEn) "All managed apps" else "관리 앱 전체", fontSize = DigitsTextSize.caption) }
                        )
                    }

                    if (!isAllManaged && candidateApps.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedPkg == null,
                                onClick = {
                                    selectedPkg = null
                                    selectedAppName = ""
                                },
                                label = { Text(if (isEn) "None" else "선택 안 함", fontSize = DigitsTextSize.caption) }
                            )
                            candidateApps.forEach { (pkg, name) ->
                                val mins = (appsUsage.firstOrNull { it.packageName == pkg }?.usageTimeMillis ?: 0L) / 60_000L
                                FilterChip(
                                    selected = selectedPkg == pkg,
                                    onClick = {
                                        if (selectedPkg != pkg) appTouched = false
                                        selectedPkg = pkg
                                        selectedAppName = name
                                    },
                                    label = {
                                        val labelText = if (mins > 0) "$name · ${mins}min" else name
                                        Text(labelText, fontSize = DigitsTextSize.caption, maxLines = 1)
                                    }
                                )
                            }
                        }
                    }

                    if (selectedPkg != null) {
                        GoalRangeSlider(
                            value = selectedAppLimit,
                            spec = appSpec,
                            unit = "min",
                            todayLabel = if (isEn) "Today" else "오늘",
                            averageLabel = if (isEn) "7-day avg" else "7일 평균",
                            onChange = { appTouched = true; selectedAppLimit = it }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                // 3. 잠금 해제 횟수 제한
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (isEn) "3. Unlock limit" else "3. 잠금 해제 한도", fontWeight = FontWeight.Bold, fontSize = DigitsTextSize.body)
                        Text("${selectedUnlockLimit}${com.digitscore.app.i18n.countUnit()}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = DigitsTextSize.bodyLarge)
                    }
                    GoalRangeSlider(
                        value = selectedUnlockLimit,
                        spec = unlockSpec,
                        unit = com.digitscore.app.i18n.countUnit(),
                        todayLabel = if (isEn) "Today" else "오늘",
                        averageLabel = if (isEn) "7-day avg" else "7일 평균",
                        onChange = { unlockTouched = true; selectedUnlockLimit = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isSeparateWeekdayWeekend) {
                        val targets = com.digitscore.app.model.CustomGoalTargets(selectedScore, selectedPkg, selectedAppName, selectedAppLimit, selectedUnlockLimit)
                        if (editingWeekend) {
                            com.digitscore.app.data.DailyGoalStore.saveWeekendGoalTargets(context, targets)
                        } else {
                            com.digitscore.app.data.DailyGoalStore.saveWeekdayGoalTargets(context, targets)
                        }
                        if (editingWeekend == isTodayWeekend) {
                            onSave(selectedScore, selectedPkg, selectedAppName, selectedAppLimit, selectedUnlockLimit)
                        } else {
                            onDismiss()
                        }
                    } else {
                        onSave(selectedScore, selectedPkg, selectedAppName, selectedAppLimit, selectedUnlockLimit)
                    }
                }
            ) {
                Text(if (isEn) "Save goals" else "목표 저장", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isEn) "Cancel" else "취소")
            }
        }
    )
}

/**
 * 범위가 지금 값·최근 기록에 맞춰지는 목표 슬라이더.
 * 아래 줄에 범위 양 끝과 기준점(오늘·최근 평균)을 슬라이더 위치에 맞춰 표시합니다.
 */
@Composable
private fun GoalRangeSlider(
    value: Int,
    spec: com.digitscore.app.model.GoalSliderSpec,
    unit: String,
    todayLabel: String,
    averageLabel: String,
    onChange: (Int) -> Unit
) {
    Column {
        Slider(
            value = value.coerceIn(spec.min, spec.max).toFloat(),
            onValueChange = { onChange(spec.snap(it)) },
            valueRange = spec.min.toFloat()..spec.max.toFloat(),
            // 눈금 점은 그리지 않고(칸이 많으면 점이 빽빽해짐) 값만 단위에 맞춰 끊습니다.
            steps = 0,
            modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${spec.min}$unit", fontSize = DigitsTextSize.micro, color = MaterialTheme.colorScheme.outline)
            val refs = listOfNotNull(
                spec.today?.let { "$todayLabel $it$unit" },
                spec.recentAverage?.let { "$averageLabel $it$unit" }
            ).joinToString(" · ")
            if (refs.isNotEmpty()) {
                Text(refs, fontSize = DigitsTextSize.micro, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
            }
            Text("${spec.max}$unit", fontSize = DigitsTextSize.micro, color = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
private fun GuidanceSummaryCard(guidance: CoreIndexGuidance, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        shape = MaterialTheme.shapes.large
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("지금의 한 가지 제안", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(guidanceRecommendationText(guidance), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(guidanceCauseText(guidance), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DetailChevron(tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
internal fun CoreIndexSparklineContent(
    currentScore: Int,
    samples: List<CoreIndexSampleEntity>,
    isEn: Boolean,
    isTrackingLive: Boolean,
    modifier: Modifier = Modifier,
    /** 목표 지수(점선). null이면 그리지 않습니다. */
    goalScore: Int? = null,
    /** 시간대별 평균(점선)과 보통 범위(평균 ± 1 표준편차, 옅은 띠). 날짜별 요일 유형 칸을 돌려줍니다. */
    benchmarkCellFor: ((java.time.LocalDate) -> com.digitscore.app.data.benchmark.BenchmarkTable.Cell?)? = null,
    /** true면 24시간을 화면 폭에 맞춰 옆으로 넘기지 않습니다. */
    fitWidth: Boolean = false,
    /** 작게 그릴 때 최고·최저·시간 글자를 뺍니다. */
    compact: Boolean = false,
    /**
     * 옆으로 넘긴 정도(0 = 가장 최근이 오른쪽 끝, 1 = 가장 앞). 주어지면 그래프는 손가락을 받지 않고 이 값대로만 옮겨 그립니다.
     * 홈은 그림을 위에 겹친 층에서 그리고 손가락은 아래 목록 쪽 자리([homeChartGestures])가 받기 때문입니다.
     */
    scrollFraction: (() -> Float)? = null
) {
    val tierColor = coreIndexTierColor(currentScore)
    val scrollState = rememberScrollState()

    LaunchedEffect(scrollState.maxValue) {
        if (scrollState.maxValue > 0) {
            scrollState.scrollTo(scrollState.maxValue)
        }
    }

    if (samples.size < 2) {
        // Surface는 아래로 가는 손가락을 막으므로 바탕만 칠한 Box를 씁니다(홈에서 겹친 층이 목록 밀기를 막지 않게).
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .clip(DigitsShape.sm)
                .background(MaterialTheme.colorScheme.tile.copy(alpha = 0.5f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = when {
                            !isTrackingLive -> if (isEn) "Tracking is off" else "추적이 꺼져 있습니다"
                            isEn -> "Live tracking active"
                            else -> "실시간 추적 진행 중"
                        },
                        fontSize = DigitsTextSize.caption,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when {
                            !isTrackingLive -> if (isEn) "Turn it on in Settings to keep the index moving" else "설정에서 켜면 지수가 다시 움직입니다"
                            isEn -> "Trend records every 5 minutes"
                            else -> "5min마다 점수 추세가 기록됩니다"
                        },
                        fontSize = DigitsTextSize.tiny,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
    } else {
        val outlineColorInt = MaterialTheme.colorScheme.outline.toArgb()
        val onSurfaceColorInt = MaterialTheme.colorScheme.onSurface.toArgb()

        BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
            val viewportWidth = maxWidth
            val chartWidth = if (fitWidth) viewportWidth else maxOf(viewportWidth, viewportWidth * HOME_CHART_WIDTH_RATIO)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    // 폭에 맞춘 그래프나 밖에서 넘기는 그래프는 손가락을 받지 않습니다(위아래 밀기를 목록이 그대로 받게).
                    .then(
                        when {
                            scrollFraction != null -> Modifier.clipToBounds()
                            fitWidth -> Modifier
                            else -> Modifier.horizontalScroll(scrollState)
                        }
                    )
            ) {
                Box(
                    modifier = Modifier
                        .then(
                            if (scrollFraction != null) Modifier
                                .wrapContentWidth(Alignment.Start, unbounded = true)
                                .graphicsLayer {
                                    val extra = (chartWidth - viewportWidth).toPx()
                                    translationX = -extra * (1f - scrollFraction().coerceIn(0f, 1f))
                                }
                            else Modifier
                        )
                        .width(chartWidth)
                        .fillMaxHeight()   // 헤더를 뺀 나머지 높이 = 왼쪽 게이지 열 높이에 맞춤
                ) {
                    val highLabelArgb = ScoreGreenText.toArgb()
                    val lowLabelArgb = ScoreRedText.toArgb()
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val hPx = size.height
                        // 위: 최고 라벨 자리, 아래: 시간축 글자 자리 (글자 크기 설정에 맞춰 늘어남)
                        val topPadding = if (compact) 3.dp.toPx() else DigitsTextSize.chart.toPx() + 6.dp.toPx()
                        val bottomPadding = if (compact) 3.dp.toPx() else DigitsTextSize.chart.toPx() + 6.dp.toPx()
                        val chartH = hPx - topPadding - bottomPadding

                        val now = System.currentTimeMillis()
                        val windowStartMillis = now - 24L * 3600_000L
                        val zone = java.time.ZoneId.systemDefault()
                        // 시간대별 평균·보통 범위: 창 안의 매시 정각마다 그 시간 칸(없으면 하루 평균)을 씁니다.
                        val bandPoints: List<Triple<Long, Double, Double>> = benchmarkCellFor?.let { cellFor ->
                            val firstHour = (windowStartMillis / 3_600_000L) * 3_600_000L
                            generateSequence(firstHour) { it + 3_600_000L }.takeWhile { it <= now + 3_600_000L }.mapNotNull { ts ->
                                val t = java.time.Instant.ofEpochMilli(ts).atZone(zone)
                                val cell = cellFor(t.toLocalDate()) ?: return@mapNotNull null
                                val stat = cell.hourly.getOrNull(t.hour) ?: cell.avg ?: return@mapNotNull null
                                Triple(ts, stat.mean, stat.sd)
                            }.toList()
                        } ?: emptyList()
                        val allScores = samples.map { it.exactScore } + listOf(currentScore.toDouble()) +
                            listOfNotNull(goalScore?.toDouble()) + bandPoints.map { it.second }
                        val rawMin = allScores.minOrNull() ?: currentScore.toDouble()
                        val rawMax = allScores.maxOrNull() ?: currentScore.toDouble()
                        val scoreRange = rawMax - rawMin

                        val targetSpan = maxOf(16.0, scoreRange + 6.0)
                        val centerScore = (rawMin + rawMax) / 2.0
                        var yMin = (centerScore - targetSpan / 2.0).coerceIn(0.0, 100.0 - targetSpan)
                        var yMax = (yMin + targetSpan).coerceAtMost(100.0)
                        if (yMax - yMin < targetSpan) {
                            yMin = (yMax - targetSpan).coerceAtLeast(0.0)
                        }

                        fun yPos(score: Double): Float =
                            topPadding + chartH * (1f - ((score - yMin) / (yMax - yMin)).toFloat().coerceIn(0f, 1f))

                        fun drawZone(bottomScore: Double, topScore: Double, color: Color) {
                            val boundedTop = topScore.coerceAtMost(yMax)
                            val boundedBottom = bottomScore.coerceAtLeast(yMin)
                            if (boundedBottom < boundedTop) {
                                val yTop = yPos(boundedTop)
                                val yBottom = yPos(boundedBottom)
                                drawRect(
                                    color = color,
                                    topLeft = Offset(0f, yTop),
                                    size = Size(w, yBottom - yTop)
                                )
                            }
                        }

                        drawZone(80.0, 100.0, ScoreGreen.copy(alpha = 0.07f))
                        drawZone(60.0, 80.0, ScoreYellow.copy(alpha = 0.04f))
                        drawZone(40.0, 60.0, ScoreOrange.copy(alpha = 0.05f))
                        drawZone(0.0, 40.0, ScoreRed.copy(alpha = 0.08f))

                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)

                        if (goalScore == null && 80.0 in yMin..yMax) {
                            val y80 = yPos(80.0)
                            drawLine(
                                color = ScoreGreen.copy(alpha = 0.45f),
                                start = Offset(0f, y80),
                                end = Offset(w, y80),
                                strokeWidth = 1.0f.dp.toPx(),
                                pathEffect = dashEffect
                            )
                        }

                        if (goalScore == null && 40.0 in yMin..yMax) {
                            val y40 = yPos(40.0)
                            drawLine(
                                color = ScoreRed.copy(alpha = 0.45f),
                                start = Offset(0f, y40),
                                end = Offset(w, y40),
                                strokeWidth = 1.0f.dp.toPx(),
                                pathEffect = dashEffect
                            )
                        }

                        val duration = (24L * 3600_000L).toDouble()
                        fun xPos(ts: Long): Float =
                            (((ts - windowStartMillis).toDouble() / duration).coerceIn(0.0, 1.0) * w).toFloat()

                        // 보통 범위 띠와 평균 점선 (BenchmarkChartStyle과 같은 색·모양)
                        if (bandPoints.size >= 2) {
                            val band = Path()
                            bandPoints.forEachIndexed { i, (ts, mean, sd) ->
                                val x = xPos(ts); val y = yPos(mean + sd)
                                if (i == 0) band.moveTo(x, y) else band.lineTo(x, y)
                            }
                            bandPoints.asReversed().forEach { (ts, mean, sd) -> band.lineTo(xPos(ts), yPos(mean - sd)) }
                            band.close()
                            drawPath(band, BenchmarkChartStyle.bandColor)
                            val avg = Path()
                            bandPoints.forEachIndexed { i, (ts, mean, _) ->
                                if (i == 0) avg.moveTo(xPos(ts), yPos(mean)) else avg.lineTo(xPos(ts), yPos(mean))
                            }
                            drawPath(avg, BenchmarkChartStyle.averageColor, style = Stroke(
                                width = 1.4f.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()), 0f)))
                        }
                        goalScore?.takeIf { it.toDouble() in yMin..yMax }?.let { goal ->
                            val yGoal = yPos(goal.toDouble())
                            drawLine(BenchmarkChartStyle.goalColor, Offset(0f, yGoal), Offset(w, yGoal), 1.2f.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 3.dp.toPx()), 0f))
                        }

                        // X축 3시간 간격 및 05:00 논리적 하루 기준선 표시
                        val vertDash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        val calAxis = Calendar.getInstance().apply {
                            timeInMillis = windowStartMillis
                            set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                            val hour = get(Calendar.HOUR_OF_DAY)
                            val rem = Math.floorMod(hour - 5, 3)
                            add(Calendar.HOUR_OF_DAY, if (rem == 0) 0 else (3 - rem))
                        }
                        val paintAxis = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            color = outlineColorInt
                            textSize = DigitsTextSize.chart.toPx()
                        }
                        val paintDayBoundary = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            color = onSurfaceColorInt
                            textSize = DigitsTextSize.chart.toPx()
                            isFakeBoldText = true
                        }
                        while (!compact && calAxis.timeInMillis <= now) {
                            val ts = calAxis.timeInMillis
                            val x = xPos(ts)
                            val h = calAxis.get(Calendar.HOUR_OF_DAY)
                            val isLogicalDayStart = (h == 5)

                            drawLine(
                                color = if (isLogicalDayStart) Color.Gray.copy(alpha = 0.35f) else Color.Gray.copy(alpha = 0.15f),
                                start = Offset(x, topPadding),
                                end = Offset(x, hPx - bottomPadding),
                                strokeWidth = if (isLogicalDayStart) 1.2f.dp.toPx() else 0.8f.dp.toPx(),
                                pathEffect = vertDash
                            )

                            if (isLogicalDayStart) {
                                val month = calAxis.get(Calendar.MONTH) + 1
                                val day = calAxis.get(Calendar.DAY_OF_MONTH)
                                val dateStr = "$month/$day"
                                drawContext.canvas.nativeCanvas.drawText(
                                    dateStr,
                                    (x - paintDayBoundary.measureText(dateStr) / 2f).coerceIn(0f, w - paintDayBoundary.measureText(dateStr)),
                                    hPx - 3.dp.toPx(),
                                    paintDayBoundary
                                )
                            } else {
                                val hourStr = String.format(Locale.getDefault(), "%02d:00", h)
                                drawContext.canvas.nativeCanvas.drawText(
                                    hourStr,
                                    (x - paintAxis.measureText(hourStr) / 2f).coerceIn(0f, w - paintAxis.measureText(hourStr)),
                                    hPx - 3.dp.toPx(),
                                    paintAxis
                                )
                            }
                            calAxis.add(Calendar.HOUR_OF_DAY, 3)
                        }

                        // 샘플 라인 및 영역 그리기
                        val path = Path()
                        val fillPath = Path()

                        samples.forEachIndexed { i, s ->
                            val x = xPos(s.timestampMillis)
                            val y = yPos(s.exactScore)

                            if (i == 0) {
                                path.moveTo(x, y)
                                fillPath.moveTo(x, hPx - bottomPadding)
                                fillPath.lineTo(x, y)
                            } else {
                                path.lineTo(x, y)
                                fillPath.lineTo(x, y)
                            }
                        }

                        val lastSample = samples.last()
                        val lastX = xPos(lastSample.timestampMillis)
                        fillPath.lineTo(lastX, hPx - bottomPadding)
                        fillPath.close()

                        val areaBrush = Brush.verticalGradient(
                            colors = listOf(
                                ScoreGreen.copy(alpha = 0.22f),
                                ScoreYellow.copy(alpha = 0.10f),
                                ScoreRed.copy(alpha = 0.02f)
                            ),
                            startY = topPadding,
                            endY = hPx - bottomPadding
                        )
                        drawPath(path = fillPath, brush = areaBrush)

                        val lineBrush = Brush.verticalGradient(
                            colors = listOf(ScoreGreen, ScoreYellow, ScoreRed),
                            startY = topPadding,
                            endY = hPx - bottomPadding
                        )
                        drawPath(
                            path = path,
                            brush = lineBrush,
                            style = Stroke(width = 2.0f.dp.toPx(), cap = StrokeCap.Round)
                        )

                        val maxSample = samples.maxByOrNull { it.exactScore }
                        val minSample = samples.minByOrNull { it.exactScore }
                        val paintGreen = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            color = highLabelArgb; textSize = DigitsTextSize.chart.toPx(); isFakeBoldText = true
                        }
                        val paintRed = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            color = lowLabelArgb; textSize = DigitsTextSize.chart.toPx(); isFakeBoldText = true
                        }
                        // 라벨은 실제 글자 폭을 재서 차트 안쪽에 둡니다 (양 끝 잘림 방지).
                        fun labelX(centerX: Float, text: String, paint: android.graphics.Paint): Float {
                            val tw = paint.measureText(text)
                            return (centerX - tw / 2f).coerceIn(2.dp.toPx(), (w - tw - 2.dp.toPx()).coerceAtLeast(2.dp.toPx()))
                        }
                        val calPoint = Calendar.getInstance()
                        maxSample?.takeIf { !compact }?.let { s ->
                            val mx = xPos(s.timestampMillis)
                            val my = yPos(s.exactScore)
                            calPoint.timeInMillis = s.timestampMillis
                            val timeStr = String.format(Locale.getDefault(), "%02d:%02d", calPoint.get(Calendar.HOUR_OF_DAY), calPoint.get(Calendar.MINUTE))
                            drawCircle(ScoreGreen, 2.2.dp.toPx(), Offset(mx, my))
                            val highText = if (isEn) "High ${points(s.exactScore)}P ($timeStr)" else "최고 ${points(s.exactScore)}P ($timeStr)"
                            drawContext.canvas.nativeCanvas.drawText(
                                highText,
                                labelX(mx, highText, paintGreen),
                                (my - 4.dp.toPx()).coerceAtLeast(paintGreen.textSize),
                                paintGreen
                            )
                        }
                        minSample?.takeIf { !compact }?.let { s ->
                            val mx = xPos(s.timestampMillis)
                            val my = yPos(s.exactScore)
                            calPoint.timeInMillis = s.timestampMillis
                            val timeStr = String.format(Locale.getDefault(), "%02d:%02d", calPoint.get(Calendar.HOUR_OF_DAY), calPoint.get(Calendar.MINUTE))
                            drawCircle(ScoreRed, 2.2.dp.toPx(), Offset(mx, my))
                            val lowText = if (isEn) "Low ${points(s.exactScore)}P ($timeStr)" else "최저 ${points(s.exactScore)}P ($timeStr)"
                            drawContext.canvas.nativeCanvas.drawText(
                                lowText,
                                labelX(mx, lowText, paintRed),
                                (my + paintRed.textSize + 3.dp.toPx()).coerceAtMost(hPx - bottomPadding - 2.dp.toPx()),
                                paintRed
                            )
                        }

                        val lastY = yPos(lastSample.exactScore)
                        val lastTierColor = coreIndexTierColor(lastSample.exactScore.roundToInt())
                        drawCircle(
                            color = lastTierColor.copy(alpha = 0.25f),
                            radius = 6.dp.toPx(),
                            center = Offset(lastX, lastY)
                        )
                        drawCircle(
                            color = tierColor,
                            radius = 3.dp.toPx(),
                            center = Offset(lastX, lastY)
                        )
                    }
                }
            }
            // 왼쪽으로 넘긴 그래프가 잘려 보이지 않게(예: ':00') 가장자리를 카드 색으로 흐림
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(18.dp)
                    .fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(
                            listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0f))
                        )
                    )
            )
        }
    }
}

@Composable
private fun GuidanceDetailDialog(
    guidance: CoreIndexGuidance,
    onDismiss: () -> Unit,
    onNavigateToStatistics: () -> Unit
) {
    val context = LocalContext.current
    val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEn) "Last 24 Hours Flow" else "최근 24시간 사용 흐름", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                InsightCard(if (isEn) "Why Score Changed" else "지수가 움직인 이유") {
                    Text(guidanceCauseText(guidance), fontSize = DigitsTextSize.body, fontWeight = FontWeight.Medium)
                    Text(
                        if (isEn) {
                            if (guidance.scoreChange > 0) "+${guidance.scoreChange}P compared to previous record."
                            else if (guidance.scoreChange < 0) "-${-guidance.scoreChange}P compared to previous record."
                            else "Score is unchanged, but usage trends continue updating."
                        } else {
                            if (guidance.scoreChange > 0) "직전 기록보다 ${guidance.scoreChange}P 올랐습니다."
                            else if (guidance.scoreChange < 0) "직전 기록보다 ${-guidance.scoreChange}P 낮아졌습니다."
                            else "직전 기록과 같은 점수지만 사용 흐름은 계속 갱신됩니다."
                        },
                        fontSize = DigitsTextSize.label,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                InsightCard(if (isEn) "Estimated Recovery" else "회복 예상") {
                    Text(
                        guidance.recoveryMinutes?.let {
                            if (isEn) "About ${it}min of screen break may reach ${guidance.recoveryTargetScore}P."
                            else "약 ${it}min 화면을 쉬면 ${guidance.recoveryTargetScore}P로 예상됩니다."
                        } ?: if (isEn) "Recovery depends on accumulated use and screen-off rest; a near-term target is not available."
                            else "회복 속도는 누적 사용과 화면 휴식에 따라 달라집니다. 가까운 회복 시점은 아직 예측하기 어렵습니다.",
                        fontSize = DigitsTextSize.label
                    )
                }
                InsightCard(if (isEn) "Today's Summary (since 05:00)" else "오늘 요약 (05:00 기준)") {
                    Text(
                        if (isEn) "Screen ${formatMinutesToHoursAndMinutes(guidance.rollingUsageMinutes)} · Unlocks ${guidance.rollingUnlockCount}"
                        else "화면 ${formatMinutesToHoursAndMinutes(guidance.rollingUsageMinutes)} · 잠금 해제 ${guidance.rollingUnlockCount}회",
                        fontSize = DigitsTextSize.label,
                        fontWeight = FontWeight.Medium
                    )
                }
                InsightCard(if (isEn) "My Recent Baseline" else "나의 최근 기준") {
                    val recent = guidance.recentSevenDayAverage
                    val previous = guidance.previousSevenDayAverage
                    Text(
                        if (isEn) {
                            when {
                                recent == null -> "Will compare with your past trends once enough data accumulates."
                                previous == null -> "Recent average is ${recent}P. Preparing comparison baseline."
                                else -> "7-day average ${recent}P · ${if (recent >= previous) "+${recent - previous}" else "${recent - previous}"}P vs prior 7 days"
                            }
                        } else {
                            when {
                                recent == null -> "기록이 쌓이면 자신의 지난 사용 흐름과 비교합니다."
                                previous == null -> "최근 기록 평균은 ${recent}P입니다. 이전 비교 기간을 준비하고 있습니다."
                                else -> "최근 7일 평균 ${recent}P · 이전 7일 대비 ${recent - previous}P"
                            }
                        },
                        fontSize = DigitsTextSize.label
                    )
                }
                Text(guidanceRecommendationText(guidance), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        },
        confirmButton = { TextButton(onClick = onNavigateToStatistics) { Text(if (isEn) "View in Stats" else "통계에서 확인") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (isEn) "Close" else "닫기") } }
    )
}

@Composable
private fun guidanceCauseText(guidance: CoreIndexGuidance): String {
    val context = LocalContext.current
    val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
    return if (isEn) {
        when (guidance.cause) {
            CoreIndexCause.CALIBRATING -> "Calibrating and learning usage patterns."
            CoreIndexCause.CONTINUOUS_USE -> "Continuous use is the main cause of index change."
            CoreIndexCause.MANAGED_APP_USE -> "${guidance.leadingAppName ?: "Managed app"} usage is the primary load factor."
            CoreIndexCause.FREQUENT_UNLOCKS -> "Frequent screen unlocks have contributed to recent load."
            CoreIndexCause.RECOVERING -> "Recovering steadily after putting down the device."
            CoreIndexCause.STEADY -> "Recent usage patterns are well-balanced."
        }
    } else {
        when (guidance.cause) {
            CoreIndexCause.CALIBRATING -> "사용 흐름을 학습하고 있습니다."
            CoreIndexCause.CONTINUOUS_USE -> "연속 사용이 현재 지수 변화의 가장 큰 원인입니다."
            CoreIndexCause.MANAGED_APP_USE -> "${guidance.leadingAppName ?: "관리 앱"} 사용이 최근 부하의 가장 큰 원인입니다."
            CoreIndexCause.FREQUENT_UNLOCKS -> "잦은 화면 확인이 최근 부하에 반영됐습니다."
            CoreIndexCause.RECOVERING -> "화면을 내려놓은 뒤 회복이 진행 중입니다."
            CoreIndexCause.STEADY -> "최근 사용 흐름은 안정적입니다."
        }
    }
}

@Composable
private fun guidanceRecommendationText(guidance: CoreIndexGuidance): String {
    val context = LocalContext.current
    val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
    // 할 일 한 줄: 행동과 결과(P)를 항상 함께 말합니다.
    return context.coachActionText(
        com.digitscore.app.engine.CoachActionPlanner.plan(
            recommendation = guidance.recommendation,
            recoveryMinutes = guidance.recoveryMinutes,
            recoveryTargetScore = guidance.recoveryTargetScore,
            currentScore = guidance.currentScore,
            defenseLine = guidance.defenseLine,
            shortRestGain = guidance.shortRestGain
        )
    )
}

@Composable
private fun ScoreGaugeCard(
    score: Int,
    grade: ScoreTier,
    rollingScore: RollingScoreDetail?,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val gradeText = context.localizedGrade(grade)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .semantics { contentDescription = context.getString(R.string.score_accessibility, score, gradeText) },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.large
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            val useWideLayout = maxWidth >= 560.dp
            if (useWideLayout) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CoreIndexGauge(
                        score = score,
                        grade = gradeText,
                        modifier = Modifier.width(96.dp),
                        iconSize = 48.dp
                    )
                    ScoreGaugeSummary(
                        rollingScore = rollingScore,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CoreIndexGauge(
                        score = score,
                        grade = gradeText,
                        modifier = Modifier.width(80.dp),
                        iconSize = 38.dp
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${stringResource(R.string.digitscore_score)} · ${stringResource(R.string.cumulative_index_label)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            ScoreDetailAffordance()
                        }
                        HeroMetric(
                            label = stringResource(R.string.continuous_usage),
                            value = formatMinutesToHoursAndMinutes(rollingScore?.continuousUsageMinutes ?: 0L),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreGaugeSummary(
    rollingScore: RollingScoreDetail?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "${stringResource(R.string.digitscore_score)} · ${stringResource(R.string.cumulative_index_label)}",
            style = MaterialTheme.typography.titleMedium
        )
        HeroMetric(
            label = stringResource(R.string.continuous_usage),
            value = formatMinutesToHoursAndMinutes(rollingScore?.continuousUsageMinutes ?: 0L),
            modifier = Modifier.fillMaxWidth()
        )
        ScoreDetailAffordance()
    }
}

@Composable
private fun ScoreStatusChip(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .background(
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                MaterialTheme.shapes.small
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

@Composable
private fun HeroMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.small)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ScoreDetailAffordance() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.tap_score_details),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline
        )
        DetailChevron()
    }
}

@Composable
private fun ScoreStatsRow(
    breakdown: com.digitscore.app.data.CoreIndexBreakdown,
    longestRest: com.digitscore.app.data.LongestRest.Rest?,
    screenTimeMillis: Long,
    unlockCount: Int,
    distractingMillis: Long,
    onScreenTimeClick: () -> Unit,
    onUnlockClick: () -> Unit,
    onDistractingClick: () -> Unit,
    onRestClick: () -> Unit
) {
    val context = LocalContext.current
    val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
    val screenMinutes = screenTimeMillis / 60_000L
    val distractingMinutes = distractingMillis / 60_000L
    val hasBreakdown = breakdown != com.digitscore.app.data.CoreIndexBreakdown.EMPTY
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (hasBreakdown) {
            // 큰 글자는 실제 사용량(시간·횟수), 아래 줄은 그만큼이 지수에 준 효과(±P)
            // 관리 앱(가장 큰 감점 원인) · 잠금 해제 · 가장 긴 쉼(길게 쉴수록 크게 오름)
            fun effect(value: Double) = (if (isEn) "Index " else "지수 ") + formatPoints(value)
            StatisticCard(
                label = if (isEn) "Managed" else "관리 앱",
                value = com.digitscore.app.i18n.formatMinutesSmallUnit(distractingMinutes),
                caption = effect(breakdown.managedApps),
                captionColor = pointsColor(breakdown.managedApps),
                icon = Icons.Rounded.HourglassBottom,
                onClick = onDistractingClick,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            StatisticCard(
                label = if (isEn) "Unlocks" else "잠금 해제",
                value = com.digitscore.app.i18n.formatCountSmallUnit(unlockCount),
                caption = effect(breakdown.unlocks),
                captionColor = pointsColor(breakdown.unlocks),
                icon = Icons.Rounded.LockOpen,
                onClick = onUnlockClick,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            StatisticCard(
                label = if (isEn) "Longest rest" else "가장 긴 쉼",
                // 가장 길게 쉰 한 번과 그동안 오른 지수 (24시간 전체 회복이 아님)
                value = com.digitscore.app.i18n.formatMinutesSmallUnit(longestRest?.minutes ?: 0L),
                caption = effect(longestRest?.gain?.coerceAtLeast(0.0) ?: 0.0),
                captionColor = pointsColor(longestRest?.gain?.coerceAtLeast(0.0) ?: 0.0),
                icon = Icons.Rounded.Bedtime,
                onClick = onRestClick,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        } else {
            // 분해 기록이 쌓이기 전에는 원값을 보여 줍니다.
            StatisticCard(
                label = if (isEn) "Screen" else "화면",
                value = com.digitscore.app.i18n.formatMinutesSmallUnit(screenMinutes),
                icon = Icons.Rounded.PhoneAndroid,
                onClick = onScreenTimeClick,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            StatisticCard(
                label = if (isEn) "Unlocks" else "잠금 해제",
                value = com.digitscore.app.i18n.formatCountSmallUnit(unlockCount),
                icon = Icons.Rounded.LockOpen,
                onClick = onUnlockClick,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            StatisticCard(
                label = if (isEn) "Managed" else "관리",
                value = com.digitscore.app.i18n.formatMinutesSmallUnit(distractingMinutes),
                icon = Icons.Rounded.HourglassBottom,
                onClick = onDistractingClick,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
    }
}

/** 지수 영향 표기: 1P 미만은 소수 한 자리, 그 이상은 정수. 예) -6P, +0.4P, 0P */
internal fun formatPoints(value: Double): String {
    val abs = kotlin.math.abs(value)
    if (abs < 0.05) return "0P"
    val body = if (abs < 1.0) String.format(java.util.Locale.US, "%.1f", abs) else kotlin.math.round(abs).toInt().toString()
    return (if (value > 0) "+" else "-") + body + "P"
}

@Composable
private fun pointsColor(value: Double): androidx.compose.ui.graphics.Color = when {
    value <= -0.05 -> ScoreRedText
    value >= 0.05 -> ScoreGreenText
    else -> MaterialTheme.colorScheme.onSurface
}

@Composable
private fun StatisticCard(
    label: String,
    value: Any,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    valueColor: androidx.compose.ui.graphics.Color? = null,
    caption: String? = null,
    captionColor: androidx.compose.ui.graphics.Color? = null
) {
    var labelClipped by remember(label) { mutableStateOf(false) }
    Card(
        modifier = modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = DigitsShape.md
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp, horizontal = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = label,
                        fontSize = DigitsTextSize.label,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        onTextLayout = { if (it.hasVisualOverflow) labelClipped = true }
                    )
                }
                // 큰 글씨이거나 이름이 잘리면 꺾쇠를 빼서 이름을 다 보여 줌 (칸 전체를 누를 수 있음)
                if (androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.15f && !labelClipped) DetailChevron()
            }
            if (value is androidx.compose.ui.text.AnnotatedString) {
                com.digitscore.app.i18n.Text(
                    text = value,
                    fontSize = DigitsTextSize.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
            } else {
                Text(
                    text = value.toString(),
                    fontSize = DigitsTextSize.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = valueColor ?: MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
            }
            caption?.let {
                Text(
                    text = it,
                    fontSize = DigitsTextSize.caption,
                    fontWeight = if (captionColor != null) FontWeight.Bold else null,
                    color = captionColor ?: MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun AppUsageItemCard(appUsage: AppUsage, onClick: () -> Unit) {
    val categoryColor = appRatingColor(appUsage.categoryType)
    val context = LocalContext.current
    val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = DigitsShape.md
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = appUsage.appName, fontSize = DigitsTextSize.bodyLarge, fontWeight = FontWeight.Bold)
                Text(
                    text = "${appUsage.categoryType.displayName} · ${if (isEn) "Today" else "오늘"} ${appUsage.sessionCount}${com.digitscore.app.i18n.countUnit()}",
                    fontSize = DigitsTextSize.caption,
                    color = categoryColor
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = formatInsightDuration(appUsage.usageTimeMillis), fontSize = DigitsTextSize.bodyLarge, fontWeight = FontWeight.Bold)
                DetailChevron()
            }
        }
    }
}

private fun formatMinutesToHoursAndMinutes(minutes: Long): String {
    val safeMinutes = minutes.coerceAtLeast(0L)
    return "${safeMinutes}min"
}

// =========================================================================
// 상세 다이얼로그 컴포넌트들
// =========================================================================

@Composable
private fun RollingScoreDetailDialog(
    rollingScore: RollingScoreDetail?,
    onDismiss: () -> Unit,
    onNavigateToStatistics: () -> Unit
) {
    val detail = rollingScore
    val config = com.digitscore.app.engine.CumulativeScoreConfig.CURRENT
    fun mins(v: Long) = com.digitscore.app.i18n.formatMinutesSmallUnit(v)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.score_detail_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(stringResource(R.string.score_points, detail?.finalScore ?: 80), fontSize = DigitsTextSize.heroLarge, fontWeight = FontWeight.Bold)
                Text(rollingStatusText(detail))
                BreakdownRow(
                    stringResource(R.string.recent_usage),
                    mins(detail?.recentUsageMinutes ?: 0L),
                    stringResource(R.string.recent_usage_desc)
                )
                BreakdownRow(
                    stringResource(R.string.acute_load),
                    mins((detail?.acuteLoad ?: 0.0).roundToLong()),
                    stringResource(
                        R.string.acute_load_desc,
                        config.accelerationStartMinutes.roundToInt(),
                        config.accelerationStepMinutes.roundToInt(),
                        (config.managedAcceleration * 100).roundToInt(),
                        String.format(Locale.US, "%.1f", config.maxManagedMultiplier),
                        config.momentumRestDecayRate.roundToInt()
                    )
                )
                BreakdownRow(
                    stringResource(R.string.rolling_load),
                    AnnotatedString(recoverySlowdownText(detail?.rollingLoad ?: 0.0)),
                    stringResource(
                        R.string.rolling_load_desc,
                        config.accelerationStartMinutes.roundToInt(),
                        config.burdenHalfLifeAwakeHours.roundToInt()
                    )
                )
                if ((detail?.lateNightCarryoverLoad ?: 0.0) >= 0.05) {
                    BreakdownRow(
                        stringResource(R.string.late_night_carryover_load),
                        AnnotatedString(String.format("%.1f", detail?.lateNightCarryoverLoad ?: 0.0))
                    )
                }
                if ((detail?.sleepRestMinutes ?: 0L) > 0L) {
                    BreakdownRow(stringResource(R.string.sleep_rest_time), mins(detail?.sleepRestMinutes ?: 0L))
                    if ((detail?.postWakeRestMinutes ?: 0L) > 0L) {
                        BreakdownRow(stringResource(R.string.post_wake_rest_time), mins(detail?.postWakeRestMinutes ?: 0L))
                    }
                    BreakdownRow(stringResource(R.string.effective_recovery_time), mins(detail?.effectiveRecoveryMinutes ?: 0L))
                }
                Text(
                    stringResource(R.string.score_method_note),
                    fontSize = DigitsTextSize.label,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onNavigateToStatistics) { Text(stringResource(R.string.view_statistics)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } }
    )
}

/** 회복 부담을 "회복 속도가 몇 % 느려지는지"로 표시합니다. 엔진: 회복량 / (1 + 부담 / 나눔값). */
internal fun recoverySlowdownPercent(burden: Double): Int {
    val divisor = com.digitscore.app.engine.CumulativeScoreConfig.CURRENT.burdenRecoveryDivisor
    if (burden <= 0.0) return 0
    return ((1.0 - 1.0 / (1.0 + burden / divisor)) * 100.0).roundToInt()
}

@Composable
private fun recoverySlowdownText(burden: Double): String {
    val pct = recoverySlowdownPercent(burden)
    return if (pct <= 0) stringResource(R.string.recovery_burden_none) else stringResource(R.string.recovery_burden_value, pct)
}

@Composable
private fun rollingStatusText(detail: RollingScoreDetail?): String {
    if (detail == null) return stringResource(R.string.score_calibrating, 0)
    return when (detail.flow) {
        ScoreFlow.CALIBRATING -> stringResource(
            R.string.score_calibrating,
            (detail.calibrationProgress * 60).roundToInt()
        )
        ScoreFlow.USING -> stringResource(
            R.string.score_using,
            detail.continuousUsageMinutes,
            recoverySlowdownText(detail.rollingLoad)
        )
        ScoreFlow.RECOVERING -> stringResource(R.string.score_recovering, detail.restMinutes)
        ScoreFlow.STEADY -> stringResource(
            R.string.score_steady,
            recoverySlowdownText(detail.rollingLoad)
        )
    }
}

@Composable
private fun BreakdownRow(title: String, value: AnnotatedString, description: String? = null) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, DigitsShape.sm)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = title, fontSize = DigitsTextSize.body, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f).padding(end = 8.dp))
            Text(
                text = value,
                fontSize = DigitsTextSize.body,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false
            )
        }
        if (description != null) {
            Text(text = description, fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * 2. 화면 사용 시간 세부 통계 다이얼로그
 */
@Composable
fun ScreenTimeDetailDialog(
    totalScreenMillis: Long,
    managedMillis: Long,
    growthMillis: Long,
    appsUsage: List<AppUsage>,
    onDismiss: () -> Unit,
    onNavigateToStatistics: () -> Unit,
    onSelectApp: (AppUsage) -> Unit
) {
    val distractingMillis = managedMillis.coerceAtLeast(0L)
    val productiveMillis = growthMillis.coerceAtLeast(0L)
    val neutralMillis = (totalScreenMillis - distractingMillis - productiveMillis).coerceAtLeast(0L)

    val context = LocalContext.current
    val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
    val reconciliation by produceState(
        initialValue = ScreenTimeReconciliationCalculator.calculate(totalScreenMillis, totalScreenMillis, 0L, 0L, 0L),
        key1 = totalScreenMillis
    ) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            ScreenTimeReconciliationCalculator.queryReconciliation(context, totalScreenMillis)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(text = if (isEn) "Screen Time (Today since 05:00)" else "오늘 화면 사용 (05:00 기준)", fontWeight = FontWeight.Bold, fontSize = DigitsTextSize.titleLarge)
                Text(
                    text = if (isEn) "Total ${formatInsightDuration(totalScreenMillis)}" else "총 ${formatInsightDuration(totalScreenMillis)}",
                    fontWeight = FontWeight.Bold,
                    fontSize = DigitsTextSize.headlineLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    // 카테고리별 요약 바
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = DigitsShape.md
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(text = if (isEn) "Time Breakdown by Category" else "카테고리별 시간 분배", fontSize = DigitsTextSize.label, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.outline)
                            CompactBarChart(
                                values = listOf(distractingMillis.toFloat(), (productiveMillis + neutralMillis).toFloat()),
                                barColor = MaterialTheme.colorScheme.primary,
                                contentDescription = UiTranslator.translate("관리 및 일반 앱 사용 시간 비교 그래프")
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                                Text(if (isEn) "Managed" else "관리", fontSize = DigitsTextSize.tiny, color = ScoreRedText)
                                Text(if (isEn) "General" else "일반", fontSize = DigitsTextSize.tiny, color = MaterialTheme.colorScheme.outline)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(text = if (isEn) "Managed apps" else "관리 앱", fontSize = DigitsTextSize.label)
                                Text(text = formatInsightDuration(distractingMillis), fontSize = DigitsTextSize.label, fontWeight = FontWeight.Bold, color = ScoreRedText)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(text = if (isEn) "General apps" else "일반 앱", fontSize = DigitsTextSize.label)
                                Text(text = formatInsightDuration(neutralMillis + productiveMillis), fontSize = DigitsTextSize.label, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.outline)
                            }
                        }
                    }
                }

                item {
                    // 디지털 웰빙과 숫자가 다른 이유
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = DigitsShape.md
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (isEn) "vs Digital Wellbeing" else "디지털 웰빙과 비교",
                                    fontSize = DigitsTextSize.label,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.outline
                                )
                                InlineHelp(
                                    title = if (isEn) "Why the numbers differ" else "숫자가 다른 이유",
                                    body = if (isEn)
                                        "Digital Wellbeing counts from midnight and includes home-screen time. DigitsCore counts from 05:00 and leaves the home screen out."
                                    else
                                        "디지털 웰빙은 자정부터 세고 홈 화면 시간도 넣습니다. DigitsCore는 05:00부터 세고 홈 화면은 뺍니다."
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = if (reconciliation.isLateNightRange) {
                                        if (isEn) "DigitsCore (since yesterday 05:00)" else "DigitsCore (어제 05:00 기준)"
                                    } else {
                                        if (isEn) "DigitsCore (since 05:00)" else "DigitsCore (05:00 기준)"
                                    },
                                    fontSize = DigitsTextSize.label
                                )
                                Text(text = com.digitscore.app.i18n.formatMinutesSmallUnit(reconciliation.digitsCoreMinutes.toLong()), fontSize = DigitsTextSize.label, fontWeight = FontWeight.Bold)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(text = if (isEn) "OS estimate (since midnight)" else "OS 기준 추정치 (자정부터)", fontSize = DigitsTextSize.label)
                                Text(text = com.digitscore.app.i18n.formatMinutesSmallUnit(reconciliation.osEstimatedMinutes.toLong()), fontSize = DigitsTextSize.label, fontWeight = FontWeight.Bold)
                            }
                            if (reconciliation.isLateNightRange && reconciliation.yesterdayUsageMinutes > 0) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(text = if (isEn) "Yesterday 05:00-midnight usage" else "어제 05:00~자정 사용분", fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.outline)
                                    Text(text = com.digitscore.app.i18n.formatMinutesSmallUnit(reconciliation.yesterdayUsageMinutes.toLong()), fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.outline)
                                }
                            }
                            if (!reconciliation.isLateNightRange && reconciliation.midnightToDawnMinutes > 0) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(text = if (isEn) "00:00-05:00 usage" else "00:00~05:00 사용분", fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.outline)
                                    Text(text = com.digitscore.app.i18n.formatMinutesSmallUnit(reconciliation.midnightToDawnMinutes.toLong()), fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.outline)
                                }
                            }
                            if (reconciliation.launcherMinutes > 0) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(text = if (isEn) "Home screen (launcher)" else "홈 화면(런처) 머문 시간", fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.outline)
                                    Text(text = com.digitscore.app.i18n.formatMinutesSmallUnit(reconciliation.launcherMinutes.toLong()), fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.outline)
                                }
                            }
                            if (reconciliation.splitScreenDeduplicatedMinutes > 0) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(text = if (isEn) "Split screen deduplication" else "분할 화면·PiP 중복 제거분", fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.outline)
                                    Text(text = com.digitscore.app.i18n.formatMinutesSmallUnit(reconciliation.splitScreenDeduplicatedMinutes.toLong()), fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.outline)
                                }
                            }
                            if (reconciliation.otherMinutes != 0) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(text = if (isEn) "Other difference" else "기타 차이", fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.outline)
                                    Text(text = com.digitscore.app.i18n.formatSignedMinutesSmallUnit(reconciliation.otherMinutes.toLong()), fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.outline)
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = if (isEn) "App Usage (Tap to configure)" else "앱별 사용 시간 (탭하여 설정 변경)",
                        fontSize = DigitsTextSize.body,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                items(appsUsage) { app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectApp(app) }
                            .background(MaterialTheme.colorScheme.surfaceVariant, DigitsShape.sm)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = app.appName, fontWeight = FontWeight.Medium, fontSize = DigitsTextSize.body)
                            Text(
                                text = "${app.categoryType.displayName} · ${if (isEn) "Today" else "오늘"} ${app.sessionCount}${com.digitscore.app.i18n.countUnit()}",
                                fontSize = DigitsTextSize.caption,
                                color = appRatingColor(app.categoryType)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = formatInsightDuration(app.usageTimeMillis),
                                fontWeight = FontWeight.Bold,
                                fontSize = DigitsTextSize.body
                            )
                            DetailChevron()
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onNavigateToStatistics) {
                Text(if (isEn) "View Weekly/Monthly Trends" else "주간/월간 추세 보기")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isEn) "Close" else "닫기")
            }
        }
    )
}

/**
 * 3. 잠금 해제 횟수 세부 통계 다이얼로그
 */
@Composable
fun UnlockDetailDialog(
    unlockCount: Int,
    onDismiss: () -> Unit,
    onNavigateToPresetSettings: () -> Unit
) {
    val context = LocalContext.current
    var insights by remember { mutableStateOf<UnlockInsights?>(null) }
    var topFirstApps by remember { mutableStateOf<List<Pair<String, com.digitscore.app.data.entity.AppDailyInteractionEntity>>>(emptyList()) }
    var topNotificationUnlocks by remember { mutableStateOf<List<Pair<String, com.digitscore.app.data.entity.AppDailyInteractionEntity>>>(emptyList()) }
    var topNotifications by remember { mutableStateOf<List<Pair<String, com.digitscore.app.data.entity.AppDailyInteractionEntity>>>(emptyList()) }
    LaunchedEffect(unlockCount) {
        insights = withContext(Dispatchers.IO) {
            UsageStatsHelper.getRolling24HourUnlockInsights(context)
        }
        val (firsts, notifUnlocks, notifs) = withContext(Dispatchers.IO) {
            val db = com.digitscore.app.data.DigitsDatabase.getInstance(context)
            val todayDate = com.digitscore.app.data.DailyGoalStore.getLogicalDateString()
            val pm = context.packageManager

            fun mapLabels(list: List<com.digitscore.app.data.entity.AppDailyInteractionEntity>) = list.map { entity ->
                val label = runCatching {
                    val appInfo = pm.getApplicationInfo(entity.packageName, 0)
                    pm.getApplicationLabel(appInfo).toString()
                }.getOrDefault(entity.packageName)
                label to entity
            }

            Triple(
                mapLabels(db.appDailyInteractionDao().getTopFirstAfterUnlock(todayDate, 5)),
                mapLabels(db.appDailyInteractionDao().getTopNotificationUnlock(todayDate, 5)),
                mapLabels(db.appDailyInteractionDao().getTopNotifications(todayDate, 5))
            )
        }
        topFirstApps = firsts
        topNotificationUnlocks = notifUnlocks
        topNotifications = notifs
    }

    val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(text = if (isEn) "Unlock In-Depth Analysis" else "오늘의 잠금 해제 정밀 분석", fontWeight = FontWeight.Bold, fontSize = DigitsTextSize.titleLarge)
                Text(
                    text = if (isEn) "${unlockCount} unlocks today (since 05:00)" else "오늘 05:00 이후 총 ${unlockCount}회",
                    fontWeight = FontWeight.Bold,
                    fontSize = DigitsTextSize.headlineLarge,
                    color = ScoreYellowText
                )
                // 참여 중일 때만: 다른 사용자 하루 평균 한 줄
                com.digitscore.app.ui.components.rememberBenchmarkTable()?.let { table ->
                    com.digitscore.app.ui.components.BenchmarkAverageLine(
                        mine = unlockCount.toDouble(),
                        stat = com.digitscore.app.ui.components.benchmarkTodayCell(table)?.unlocks,
                        format = { com.digitscore.app.i18n.formatCountSmallUnit(kotlin.math.round(it).toInt()).text },
                        estimate = table.isEstimate
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (insights == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                } else {
                    val value = requireNotNull(insights)
                    val totalUnlocks = unlockCount.coerceAtLeast(1)
                    val glanceCount = value.glanceUnlockCount
                    val glanceRatio = (glanceCount.toFloat() / totalUnlocks.toFloat()).coerceIn(0f, 1f)
                    val appUnlocks = (totalUnlocks - glanceCount).coerceAtLeast(0)

                    // 1. 습관적 순간 열람(7초 이내) vs 실제 앱 사용 분리 분석 카드
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = DigitsShape.md
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(if (isEn) "Quick Glances vs App Usage" else "짧은 확인 vs 실제 앱 사용", fontSize = DigitsTextSize.label, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.outline)
                                Text(if (isEn) "Threshold: ≤7s" else "기준: 7초 이내", fontSize = DigitsTextSize.tiny, color = MaterialTheme.colorScheme.primary)
                            }

                            // 수평 분할 막대 그래프
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                                    .clip(DigitsShape.sm)
                            ) {
                                if (glanceRatio > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .weight(glanceRatio.coerceAtLeast(0.05f))
                                            .fillMaxHeight()
                                            .background(ScoreYellow)
                                    )
                                }
                                if (1f - glanceRatio > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .weight((1f - glanceRatio).coerceAtLeast(0.05f))
                                            .fillMaxHeight()
                                            .background(ScoreGreen)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(8.dp).background(ScoreYellow, CircleShape))
                                    Text(
                                        if (isEn) "Quick Glance: ${glanceCount} (${(glanceRatio * 100).toInt()}%)"
                                        else "짧은 확인: ${glanceCount}회 (${(glanceRatio * 100).toInt()}%)",
                                        fontSize = DigitsTextSize.caption,
                                        fontWeight = FontWeight.Medium
                                    )
                                    InlineHelp(
                                        title = if (isEn) "Quick glance" else "짧은 확인",
                                        body = if (isEn) "Unlocks where the screen went off within 7 seconds without opening an app."
                                        else "앱을 열지 않고 7초 안에 화면을 끈 잠금 해제입니다."
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(8.dp).background(ScoreGreen, CircleShape))
                                    Text(
                                        if (isEn) "App Usage: ${appUnlocks}"
                                        else "앱 사용: ${appUnlocks}회",
                                        fontSize = DigitsTextSize.caption,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                        }
                    }

                    // 2. 나의 14일 최저치 / 평균 기준 카드
                    if (value.past14DaysLowestUnlock > 0) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            shape = DigitsShape.md
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(if (isEn) "My Past Trend Baseline" else "나의 과거 트렌드 기준", fontSize = DigitsTextSize.label, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.outline)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(if (isEn) "14d Low: ${value.past14DaysLowestUnlock}" else "14일 최저: ${value.past14DaysLowestUnlock}회", fontSize = DigitsTextSize.label, fontWeight = FontWeight.Medium, color = ScoreGreenText)
                                    Text(if (isEn) "Daily Avg: ${value.past14DaysAverageUnlock}" else "일평균: ${value.past14DaysAverageUnlock}회", fontSize = DigitsTextSize.label, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
                                    Text(if (isEn) "Today: ${unlockCount}" else "오늘: ${unlockCount}회", fontSize = DigitsTextSize.label, fontWeight = FontWeight.Bold, color = ScoreYellowText)
                                }
                            }
                        }
                    }

                    val busiest = value.hourlyUnlockCounts.withIndex()
                        .filter { it.value > 0 }
                        .sortedByDescending { it.value }
                        .take(3)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = DigitsShape.md
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(if (isEn) "Hourly Unlocks" else "시간대별 잠금 해제", fontSize = DigitsTextSize.label, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.outline)
                            if (busiest.isEmpty()) {
                                Text(if (isEn) "No unlock records available yet for hourly analysis." else "아직 시간대 분석에 필요한 잠금 해제 기록이 없습니다.", fontSize = DigitsTextSize.body)
                            } else {
                                CompactBarChart(
                                    values = value.hourlyUnlockCounts.map { it.toFloat() },
                                    barColor = ScoreYellow,
                                    contentDescription = UiTranslator.translate("24시간 잠금 해제 횟수 그래프")
                                )
                                RollingHourlyAxisLabels(value.windowStartMillis, value.windowEndMillis)
                                val peak = busiest.first()
                                Text(
                                    if (isEn) "Most active interval is ${rollingHourLabel(value.windowStartMillis, peak.index)} · ${peak.value} unlocks."
                                    else "가장 잦은 구간은 ${rollingHourLabel(value.windowStartMillis, peak.index)} · ${peak.value}회입니다.",
                                    fontSize = DigitsTextSize.label,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            value.averageIntervalMinutes?.let { interval ->
                                Text(
                                    if (isEn) "Unlocked once every ~${interval.coerceAtLeast(1)}min on average."
                                    else "평균 약 ${interval.coerceAtLeast(1)}min마다 한 번 열었습니다.",
                                    fontSize = DigitsTextSize.label,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = DigitsShape.md
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (isEn) "Notifications vs Unlocks" else "알림과 잠금 해제 비교", fontSize = DigitsTextSize.label, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.outline)
                            if (!value.notificationEventsSupported) {
                                Text(if (isEn) "This Android version does not support notification event comparison." else "이 Android 버전은 알림 이벤트 비교를 제공하지 않습니다.", fontSize = DigitsTextSize.body)
                            } else {
                                Text(
                                    if (isEn) "OS Notifications: ${value.notificationCount} · Unlocks: ${unlockCount}"
                                    else "받은 알림 ${value.notificationCount}건 · 잠금 해제 ${unlockCount}회",
                                    fontSize = DigitsTextSize.body,
                                    fontWeight = FontWeight.Medium
                                )
                                CompactBarChart(
                                    values = listOf(value.notificationCount.toFloat(), unlockCount.toFloat()),
                                    barColor = MaterialTheme.colorScheme.primary,
                                    contentDescription = UiTranslator.translate(
                                        "알림 ${value.notificationCount}건과 잠금 해제 ${unlockCount}회 비교 그래프"
                                    )
                                )
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                                    Text(if (isEn) "Notifications" else "알림", fontSize = DigitsTextSize.tiny, color = MaterialTheme.colorScheme.outline)
                                    Text(if (isEn) "Unlocks" else "잠금 해제", fontSize = DigitsTextSize.tiny, color = MaterialTheme.colorScheme.outline)
                                }
                                val comparison = when {
                                    value.notificationCount > 0 -> {
                                        val ratio = unlockCount.toFloat() / value.notificationCount
                                        if (isEn) "Unlocked ~${String.format(Locale.US, "%.1f", ratio)} times per notification."
                                        else "알림 1건당 약 ${String.format(Locale.US, "%.1f", ratio)}회 잠금 해제했습니다."
                                    }
                                    unlockCount > 0 -> if (isEn) "Unlocked ${unlockCount} times without any received notifications."
                                        else "받은 알림 없이도 ${unlockCount}회 잠금 해제했습니다."
                                    else -> if (isEn) "No comparative records available yet." else "아직 비교할 기록이 없습니다."
                                }
                                Text(comparison, fontSize = DigitsTextSize.label, color = MaterialTheme.colorScheme.primary)
                                Text(
                                    if (isEn) "Simple comparison of OS events; does not imply notifications directly caused unlocks."
                                    else "OS 이벤트의 단순 비교이며 알림이 잠금 해제의 직접 원인이라는 뜻은 아닙니다.",
                                    fontSize = DigitsTextSize.tiny,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }

                    // 잠금 해제 후 처음 연 앱 상위 5개
                    if (topFirstApps.isNotEmpty()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            shape = DigitsShape.md
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (isEn) "First App Opened After Unlock" else "잠금 해제 후 처음 연 앱",
                                    fontSize = DigitsTextSize.label,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.outline
                                )
                                Text(
                                    text = if (isEn) "Top 5 apps opened within 60s of unlocking."
                                    else "잠금 해제 직후 60초 안에 처음 실행한 상위 5개 앱입니다.",
                                    fontSize = DigitsTextSize.caption,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                topFirstApps.forEach { (appName, item) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(appName, fontSize = DigitsTextSize.body, fontWeight = FontWeight.Medium)
                                            Text(
                                                text = if (isEn) "Quick glance: ${item.firstAfterUnlockQuickCount}"
                                                else "짧은 확인: ${item.firstAfterUnlockQuickCount}회",
                                                fontSize = DigitsTextSize.caption,
                                                color = MaterialTheme.colorScheme.outline
                                            )
                                        }
                                        Text(
                                            text = if (isEn) "${item.firstAfterUnlockCount}${com.digitscore.app.i18n.countUnit()}" else "${item.firstAfterUnlockCount}회",
                                            fontSize = DigitsTextSize.body,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 알림이 부른 잠금 해제 상위 5개
                    if (topNotificationUnlocks.isNotEmpty()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            shape = DigitsShape.md
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (isEn) "Notification-Triggered Unlocks" else "알림이 부른 잠금 해제",
                                    fontSize = DigitsTextSize.label,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.outline
                                )
                                Text(
                                    text = if (isEn) "Apps opened within 60s of receiving a notification."
                                    else "알림을 받은 뒤 60초 안에 잠금을 풀고 실행한 상위 5개 앱입니다.",
                                    fontSize = DigitsTextSize.caption,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                val top = topNotificationUnlocks.first()
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surface, DigitsShape.sm)
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (isEn) "Turning off ${top.first}'s notifications could reduce ~${top.second.notificationUnlockCount} unlocks per day."
                                        else "${top.first} 알림을 끄면 하루 약 ${top.second.notificationUnlockCount}회 잠금 해제를 줄일 수 있습니다.",
                                        fontSize = DigitsTextSize.caption,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    TextButton(
                                        onClick = {
                                            val intent = android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, top.second.packageName)
                                                flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                                            }
                                            runCatching { context.startActivity(intent) }
                                        },
                                        modifier = Modifier.align(Alignment.End)
                                    ) {
                                        Text(if (isEn) "Notification settings" else "알림 설정 열기", fontSize = DigitsTextSize.caption)
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                topNotificationUnlocks.forEach { (appName, item) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(appName, modifier = Modifier.weight(1f), fontSize = DigitsTextSize.body, fontWeight = FontWeight.Medium)
                                        Text(
                                            text = if (isEn) "${item.notificationUnlockCount}${com.digitscore.app.i18n.countUnit()}" else "${item.notificationUnlockCount}회",
                                            fontSize = DigitsTextSize.body,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 알림을 많이 보낸 앱 상위 5개
                    if (topNotifications.isNotEmpty()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            shape = DigitsShape.md
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (isEn) "Top Notification Apps" else "알림을 많이 보낸 앱",
                                    fontSize = DigitsTextSize.label,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.outline
                                )
                                Text(
                                    text = if (isEn) "Apps that sent the most notifications today."
                                    else "오늘 알림을 가장 많이 보낸 상위 5개 앱입니다.",
                                    fontSize = DigitsTextSize.caption,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                topNotifications.forEach { (appName, item) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(appName, modifier = Modifier.weight(1f), fontSize = DigitsTextSize.body, fontWeight = FontWeight.Medium)
                                        Text(
                                            text = if (isEn) "${item.notificationCount}${com.digitscore.app.i18n.countUnit()}" else "${item.notificationCount}회",
                                            fontSize = DigitsTextSize.body,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = DigitsShape.md
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(text = if (isEn) "Unlock Management Guide" else "잠금 해제 관리 가이드", fontSize = DigitsTextSize.label, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.outline)
                        Text(
                            text = if (isEn) "Reducing subconscious phone wakeups significantly sharpens daily focus."
                            else "스마트폰을 무의식적으로 켜는 습관을 줄이면 집중력을 대폭 향상시킬 수 있습니다.",
                            fontSize = DigitsTextSize.body,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isEn) "Today's unlock counts are factored smoothly into core score usage load."
                            else "오늘 잠금 해제 횟수는 코어 지수의 사용 부하에 완만하게 반영됩니다.",
                            fontSize = DigitsTextSize.label,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onNavigateToPresetSettings) {
                Text(if (isEn) "Set Unlock Target" else "목표 잠금 해제 횟수 설정")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isEn) "Close" else "닫기")
            }
        }
    )
}

/**
 * 4. 관리 앱 세부 분석 다이얼로그
 */
@Composable
fun DistractingDetailDialog(
    distractingMillis: Long,
    appsUsage: List<AppUsage>,
    onDismiss: () -> Unit,
    onNavigateToAppSettings: () -> Unit,
    onSelectApp: (AppUsage) -> Unit
) {
    val context = LocalContext.current
    val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(text = if (isEn) "Managed Apps Detailed Analysis" else "관리 앱 상세 분석", fontWeight = FontWeight.Bold, fontSize = DigitsTextSize.titleLarge)
                Text(
                    text = if (isEn) "Total ${formatInsightDuration(distractingMillis)}" else "총 ${formatInsightDuration(distractingMillis)}",
                    fontWeight = FontWeight.Bold,
                    fontSize = DigitsTextSize.titleLarge,
                    color = ScoreRedText
                )
                com.digitscore.app.ui.components.rememberBenchmarkTable()?.let { table ->
                    com.digitscore.app.ui.components.BenchmarkAverageLine(
                        mine = distractingMillis / 60_000.0,
                        stat = com.digitscore.app.ui.components.benchmarkTodayCell(table)?.managedMinutes,
                        format = { formatInsightDuration((it * 60_000).toLong()) },
                        estimate = table.isEstimate
                    )
                }
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(
                        text = if (com.digitscore.app.model.AppCategoryPolicy.userGradesLocked) {
                            if (isEn) "Tap an app to request a grade change." else "앱을 누르면 등급 변경을 요청할 수 있습니다."
                        } else if (isEn) "List of managed apps. Tap an app to adjust its category." else "관리 대상 앱 목록입니다. 앱을 눌러 등급을 변경할 수 있습니다.",
                        fontSize = DigitsTextSize.label,
                        color = MaterialTheme.colorScheme.outline
                    )
                }

                if (appsUsage.isNotEmpty()) {
                    item {
                        CompactBarChart(
                            values = appsUsage.take(8).map { it.usageTimeMillis / 60_000f },
                            barColor = ScoreRed,
                            contentDescription = UiTranslator.translate("관리 대상 앱별 사용 시간 그래프")
                        )
                        Text(
                            text = if (isEn) "Top ${minOf(8, appsUsage.size)} apps by usage" else "사용 시간 상위 ${minOf(8, appsUsage.size)}개 앱",
                            fontSize = DigitsTextSize.tiny,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }

                if (appsUsage.isEmpty()) {
                    item {
                        Text(
                            text = if (isEn) "No managed apps used today. Great balance!" else "오늘 사용된 관리 대상 앱이 없습니다. 안정적인 사용 흐름입니다.",
                            fontSize = DigitsTextSize.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = ScoreGreenText,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                } else {
                    items(appsUsage) { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectApp(app) }
                                .background(MaterialTheme.colorScheme.surfaceVariant, DigitsShape.sm)
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = app.appName, fontWeight = FontWeight.Bold, fontSize = DigitsTextSize.body)
                                Text(
                                    text = if (isEn) "Today ${app.sessionCount} · Quick ${app.shortSessionCount}"
                                    else "오늘 ${app.sessionCount}회 · 짧은 확인 ${app.shortSessionCount}회",
                                    fontSize = DigitsTextSize.tiny,
                                    color = MaterialTheme.colorScheme.outline
                                )
                                if (app.lateNightUsageMinutes > 0) {
                                    Text(
                                        text = if (isEn) "Late night ${app.lateNightUsageMinutes}min" else "심야 사용 ${app.lateNightUsageMinutes}min",
                                        fontSize = DigitsTextSize.caption,
                                        color = ScoreOrangeText
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = formatInsightDuration(app.usageTimeMillis),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = DigitsTextSize.body,
                                    color = ScoreRedText
                                )
                                DetailChevron()
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onNavigateToAppSettings) {
                Text(if (isEn) "Manage App Categories" else "앱 등급 목록 관리")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isEn) "Close" else "닫기")
            }
        }
    )
}

/**
 * 5. 전체 앱 사용 현황 목록 다이얼로그
 */
@Composable
fun AllAppsUsageDialog(
    appsUsage: List<AppUsage>,
    onDismiss: () -> Unit,
    onSelectApp: (AppUsage) -> Unit
) {
    val context = LocalContext.current
    val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = if (isEn) "All Apps (Today since 05:00)" else "오늘 전체 앱 목록 (05:00 기준)", fontWeight = FontWeight.Bold, fontSize = DigitsTextSize.titleLarge)
        },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(appsUsage) { app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectApp(app) }
                            .background(MaterialTheme.colorScheme.surfaceVariant, DigitsShape.sm)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = app.appName, fontWeight = FontWeight.Medium, fontSize = DigitsTextSize.body)
                            Text(
                                text = "${app.categoryType.displayName} · ${if (isEn) "Today" else "오늘"} ${app.sessionCount}${com.digitscore.app.i18n.countUnit()}",
                                fontSize = DigitsTextSize.caption,
                                color = appRatingColor(app.categoryType)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = formatInsightDuration(app.usageTimeMillis),
                                fontWeight = FontWeight.Bold,
                                fontSize = DigitsTextSize.body
                            )
                            DetailChevron()
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isEn) "Close" else "닫기")
            }
        }
    )
}

/**
 * 6. 개별 앱 상세 정보 & 카테고리 즉시 변경 다이얼로그
 */
@Composable
fun AppDetailDialog(
    appUsage: AppUsage,
    onDismiss: () -> Unit,
    onGradeChanged: (com.digitscore.app.model.AppGrade) -> Unit
) {
    val context = LocalContext.current
    val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
    // 앱 목록 화면과 같은 4단계(권장/필수/일반/관리) 등급을 사용합니다.
    var selectedGrade by remember {
        mutableStateOf(
            com.digitscore.app.model.AppGrade.from(
                appUsage.categoryType,
                com.digitscore.app.model.AppCategoryPolicy.isStudyOrReadingPackage(appUsage.packageName, context)
            )
        )
    }
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    var insights by remember { mutableStateOf<AppUsageInsights?>(null) }
    // 등급 고정 중에는 고른 등급을 저장하지 않고 등급 변경 요청으로 보냅니다.
    val gradesLocked = com.digitscore.app.model.AppCategoryPolicy.userGradesLocked
    val currentGrade = remember(appUsage.packageName, appUsage.categoryType) {
        com.digitscore.app.model.AppGrade.from(
            appUsage.categoryType,
            com.digitscore.app.model.AppCategoryPolicy.isStudyOrReadingPackage(appUsage.packageName, context)
        )
    }
    var showGradeRequest by remember { mutableStateOf(false) }
    if (showGradeRequest) {
        com.digitscore.app.ui.components.GradeRequestDialog(
            appName = appUsage.appName,
            packageName = appUsage.packageName,
            current = currentGrade,
            initialDesired = selectedGrade,
            onDismiss = { showGradeRequest = false; onDismiss() }
        )
        return
    }

    LaunchedEffect(appUsage.packageName, appUsage.usageTimeMillis) {
        insights = withContext(Dispatchers.IO) {
            UsageStatsHelper.getAppUsageInsights(context, appUsage.packageName)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = appUsage.appName, fontWeight = FontWeight.Bold, fontSize = DigitsTextSize.titleLarge)
                    Text(text = appUsage.packageName, fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.outline)
                }
                Box {
                    TextButton(onClick = { categoryMenuExpanded = true }) {
                        Text(
                            selectedGrade.displayName,
                            fontSize = DigitsTextSize.caption,
                            color = appGradeColor(selectedGrade)
                        )
                        Icon(
                            Icons.Rounded.ArrowDropDown,
                            contentDescription = if (isEn) "Change category" else "균형 등급 변경",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = categoryMenuExpanded,
                        onDismissRequest = { categoryMenuExpanded = false }
                    ) {
                        com.digitscore.app.model.AppGrade.entries.forEach { grade ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            grade.displayName,
                                            fontWeight = FontWeight.Bold,
                                            color = appGradeColor(grade)
                                        )
                                        Text(grade.description, fontSize = DigitsTextSize.tiny, color = MaterialTheme.colorScheme.outline)
                                    }
                                },
                                onClick = {
                                    selectedGrade = grade
                                    categoryMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = DigitsShape.md
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(text = if (isEn) "Today's Use (since 05:00)" else "오늘 사용 (05:00 기준)", fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.outline)
                                Text(
                                    text = formatInsightDuration(appUsage.usageTimeMillis),
                                    fontSize = DigitsTextSize.title,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (appUsage.lateNightUsageMinutes > 0) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(text = if (isEn) "Late Night (00~05h)" else "심야(00~05시)", fontSize = DigitsTextSize.caption, color = ScoreOrangeText)
                                    Text(
                                        text = "${appUsage.lateNightUsageMinutes}min",
                                        fontSize = DigitsTextSize.title,
                                        fontWeight = FontWeight.Bold,
                                        color = ScoreOrangeText
                                    )
                                }
                            }
                        }
                    }
                }

                if (insights == null) {
                    item {
                        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        }
                    }
                } else {
                    val value = requireNotNull(insights)
                    item { AppTimeOfDayInsight(value) }
                    item { AppSessionInsight(value) }
                    item { AppOpenTrendInsight(value) }
                    item { AppTrendInsight(value) }
                }

                item {
                    Text(
                        if (gradesLocked) com.digitscore.app.model.GradeChangeRequest.explanation(isEn)
                        else if (isEn) "You can change the category from the menu at the top right."
                        else "등급은 우측 상단 드롭다운에서 변경할 수 있습니다.",
                        fontSize = DigitsTextSize.tiny,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        },
        confirmButton = {
            if (gradesLocked) {
                TextButton(onClick = { showGradeRequest = true }) {
                    Text(com.digitscore.app.model.GradeChangeRequest.buttonLabel(isEn), fontWeight = FontWeight.Bold)
                }
            } else {
                TextButton(
                    onClick = { onGradeChanged(selectedGrade) }
                ) {
                    Text(if (isEn) "Apply & Save" else "적용 및 저장", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isEn) "Cancel" else "취소")
            }
        }
    )
}

@Composable
private fun AppTimeOfDayInsight(insights: AppUsageInsights) {
    val context = LocalContext.current
    val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
    val busiest = insights.hourlyUsageMillis.withIndex()
        .filter { it.value >= 10_000L }
        .sortedByDescending { it.value }
        .take(3)
    InsightCard(if (isEn) "When was it used today?" else "오늘 언제 많이 사용했나요?") {
        if (busiest.isEmpty()) {
            Text(if (isEn) "No hourly usage records available yet." else "아직 분석할 시간대 기록이 없습니다.", fontSize = DigitsTextSize.label)
        } else {
            CompactBarChart(
                values = insights.hourlyUsageMillis.map { it / 60_000f },
                barColor = MaterialTheme.colorScheme.primary,
                contentDescription = UiTranslator.translate("24시간 앱 사용량 그래프")
            )
            RollingHourlyAxisLabels(insights.windowStartMillis, insights.windowEndMillis)
            val peak = busiest.first()
            Text(
                if (isEn) "Peak interval was ${rollingHourLabel(insights.windowStartMillis, peak.index)} · ${formatInsightDuration(peak.value)}."
                else "가장 많이 사용한 구간은 ${rollingHourLabel(insights.windowStartMillis, peak.index)} · ${formatInsightDuration(peak.value)}입니다.",
                fontSize = DigitsTextSize.label,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun AppSessionInsight(insights: AppUsageInsights) {
    val context = LocalContext.current
    val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
    val sessions = insights.sessionDurationsMillis
    val average = sessions.takeIf { it.isNotEmpty() }?.average()?.toLong() ?: 0L
    val longest = sessions.maxOrNull() ?: 0L
    val shortOpens = sessions.count { it in 1 until com.digitscore.app.data.HABITUAL_CHECK_THRESHOLD_MILLIS }
    val assessment = if (isEn) {
        when {
            longest >= 30 * 60_000L -> "Sessions exceeding 30 min detected."
            longest >= 15 * 60_000L -> "Moderately long continuous usage detected."
            sessions.isNotEmpty() -> "Mostly split into brief sessions."
            else -> "No session records yet."
        }
    } else {
        when {
            longest >= 30 * 60_000L -> "한 번에 30min 이상 이어진 사용이 있습니다."
            longest >= 15 * 60_000L -> "한 번에 다소 길게 사용한 구간이 있습니다."
            sessions.isNotEmpty() -> "대체로 짧게 나누어 사용했습니다."
            else -> "아직 세션 기록이 없습니다."
        }
    }
    InsightCard(if (isEn) "Were any sessions overly long?" else "한 번에 너무 길게 사용했나요?") {
        if (sessions.size >= 3) {  // 세션이 1~2개면 빈 그래프만 크게 남아 문장으로만 보여 줌
            CompactBarChart(
                values = sessions.takeLast(10).map { it / 60_000f },
                barColor = MaterialTheme.colorScheme.primary,
                warningThreshold = 30f,
                contentDescription = UiTranslator.translate("최근 앱 사용 세션 길이 그래프")
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(if (isEn) "Recent sessions" else "최근 세션", fontSize = DigitsTextSize.tiny, color = MaterialTheme.colorScheme.outline)
                Text(if (isEn) "Orange: ≥30min" else "30min 이상은 주황색", fontSize = DigitsTextSize.tiny, color = ScoreOrangeText)
            }
        }
        Text(
            if (isEn) "${sessions.size} ${if (sessions.size == 1) "session" else "sessions"} · avg ${formatInsightDuration(average)} · max ${formatInsightDuration(longest)}"
            else "${sessions.size}회 · 평균 ${formatInsightDuration(average)} · 최장 ${formatInsightDuration(longest)}",
            fontSize = DigitsTextSize.label,
            fontWeight = FontWeight.Medium
        )
        if (sessions.isNotEmpty()) {
            Text(
                if (isEn) "Opened ${if (sessions.size == 1) "once" else "${sessions.size} times"} today, including $shortOpens ${if (shortOpens == 1) "quick check" else "quick checks"}."
                else "오늘 ${sessions.size}회 열었고, 그중 짧은 확인은 ${shortOpens}회입니다.",
                fontSize = DigitsTextSize.label,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            assessment,
            fontSize = DigitsTextSize.label,
            color = if (longest >= 30 * 60_000L) ScoreOrangeText else MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun AppOpenTrendInsight(insights: AppUsageInsights) {
    val context = LocalContext.current
    val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
    val days = insights.dailyUsage.takeLast(14)
    InsightCard(if (isEn) "How often was it opened by date?" else "날짜별로 몇 번 열었나요?") {
        val rollingSessions = insights.sessionDurationsMillis
        val rollingShortCount = rollingSessions.count { it in 1 until com.digitscore.app.data.HABITUAL_CHECK_THRESHOLD_MILLIS }
        Text(
            if (isEn) "Today: ${rollingSessions.size} opens · ${rollingShortCount} quick checks"
            else "오늘 ${rollingSessions.size}회 · 짧은 확인 ${rollingShortCount}회",
            fontSize = DigitsTextSize.label,
            fontWeight = FontWeight.Medium
        )
        if (rollingSessions.size >= 5) {
            val shortRatio = (rollingShortCount * 100f / rollingSessions.size).roundToInt()
            if (shortRatio >= 60) {
                Text(
                    if (isEn) "Quick checks account for ${shortRatio}% of opens. Mindful habit check recommended."
                    else "짧은 확인이 전체 실행의 ${shortRatio}%입니다. 무의식적 실행 흐름인지 살펴보세요.",
                    fontSize = DigitsTextSize.caption,
                    color = ScoreOrangeText
                )
            }
        }
        if (days.isEmpty()) {
            Text(if (isEn) "No app open records yet." else "아직 앱 실행 기록이 없습니다.", fontSize = DigitsTextSize.label)
            return@InsightCard
        }
        val maximum = (days.maxOfOrNull { it.sessionCount } ?: 0).coerceAtLeast(1)
        val totalColor = MaterialTheme.colorScheme.primary
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
                .semantics {
                    contentDescription = UiTranslator.translate("최근 14일 앱 실행 횟수와 짧은 확인 그래프")
                }
        ) {
            val slot = size.width / days.size.coerceAtLeast(1)
            val totalWidth = (slot * 0.62f).coerceAtLeast(2.dp.toPx())
            val shortWidth = totalWidth * 0.48f
            days.forEachIndexed { index, day ->
                val totalHeight = size.height * (day.sessionCount.toFloat() / maximum)
                val shortHeight = size.height * (day.shortSessionCount.toFloat() / maximum)
                val centerX = slot * index + slot / 2f
                drawRoundRect(
                    color = totalColor,
                    topLeft = Offset(centerX - totalWidth / 2f, size.height - totalHeight),
                    size = Size(totalWidth, totalHeight),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
                )
                if (shortHeight > 0f) {
                    drawRoundRect(
                        color = ScoreOrange,
                        topLeft = Offset(centerX - shortWidth / 2f, size.height - shortHeight),
                        size = Size(shortWidth, shortHeight),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx())
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (isEn) "Total opens" else "전체 실행", fontSize = DigitsTextSize.tiny, color = MaterialTheme.colorScheme.primary)
            Text(if (isEn) "Orange: Quick checks" else "주황색 · 짧은 확인", fontSize = DigitsTextSize.tiny, color = ScoreOrangeText)
        }
    }
}

@Composable
private fun AppTrendInsight(insights: AppUsageInsights) {
    val context = LocalContext.current
    val isEn = AppLocale.currentLanguage(context) == AppLocale.ENGLISH
    val periods = listOf(
        7 to (if (isEn) "Last 7 days" else "최근 7일"),
        28 to (if (isEn) "Last 4 weeks" else "최근 4주"),
        84 to (if (isEn) "Last 12 weeks" else "최근 12주"),
        182 to (if (isEn) "Last 6 months" else "최근 6개월"),
        365 to (if (isEn) "Last 1 year" else "최근 1년")
    )
    var selectedDays by remember { mutableStateOf(84) }
    var periodMenuExpanded by remember { mutableStateOf(false) }
    val periodStart = Calendar.getInstance().apply {
        if (get(Calendar.HOUR_OF_DAY) < 5) {
            add(Calendar.DAY_OF_YEAR, -1)
        }
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_YEAR, -(selectedDays - 1))
    }.timeInMillis
    val periodUsage = insights.dailyUsage.filter { it.dayStartMillis >= periodStart }
    val completed = periodUsage.filterNot { it.isToday }
    val comparisonWindow = minOf(28, completed.size / 2)
    val recent = if (comparisonWindow > 0) completed.takeLast(comparisonWindow).map { it.usageMillis } else emptyList()
    val previous = if (comparisonWindow > 0) {
        completed.dropLast(comparisonWindow).takeLast(comparisonWindow).map { it.usageMillis }
    } else {
        emptyList()
    }
    val recentAverage = recent.takeIf { it.isNotEmpty() }?.average() ?: 0.0
    val previousAverage = previous.takeIf { it.isNotEmpty() }?.average() ?: 0.0
    val trendText = if (isEn) {
        when {
            previous.isEmpty() -> "Will compare with prior period of same length once more data accumulates."
            previousAverage == 0.0 && recentAverage > 0.0 -> "New usage detected in the last ${comparisonWindow} days."
            previousAverage == 0.0 -> "No recent change in usage volume."
            else -> {
                val percent = ((recentAverage - previousAverage) / previousAverage * 100).roundToInt()
                when {
                    percent >= 10 -> "Last ${comparisonWindow}d avg increased by ${percent}% vs prior period."
                    percent <= -10 -> "Last ${comparisonWindow}d avg decreased by ${-percent}% vs prior period."
                    else -> "Last ${comparisonWindow}d usage is similar to prior period."
                }
            }
        }
    } else {
        when {
            previous.isEmpty() -> "기록이 더 쌓이면 같은 길이의 이전 기간과 비교할 수 있습니다."
            previousAverage == 0.0 && recentAverage > 0.0 -> "최근 ${comparisonWindow}일에 새 사용 기록이 생겼습니다."
            previousAverage == 0.0 -> "최근 사용량 변화가 없습니다."
            else -> {
                val percent = ((recentAverage - previousAverage) / previousAverage * 100).roundToInt()
                when {
                    percent >= 10 -> "최근 ${comparisonWindow}일 평균이 이전 기간보다 ${percent}% 늘었습니다."
                    percent <= -10 -> "최근 ${comparisonWindow}일 평균이 이전 기간보다 ${-percent}% 줄었습니다."
                    else -> "최근 ${comparisonWindow}일 사용량은 이전 기간과 비슷합니다."
                }
            }
        }
    }

    val weekdayTotals = LongArray(7)
    val weekdayCounts = IntArray(7)
    periodUsage.forEach { day ->
        val calendar = Calendar.getInstance().apply { timeInMillis = day.dayStartMillis }
        val mondayBasedIndex = (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7
        weekdayTotals[mondayBasedIndex] += day.usageMillis
        weekdayCounts[mondayBasedIndex]++
    }
    val weekdayAverages = weekdayTotals.mapIndexed { index, total ->
        if (weekdayCounts[index] == 0) 0f else total / weekdayCounts[index] / 60_000f
    }
    val weekdayLabels = if (isEn) listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun") else listOf("월", "화", "수", "목", "금", "토", "일")
    val busiestWeekday = weekdayAverages.indices.maxByOrNull { weekdayAverages[it] }

    InsightCard(if (isEn) "Long-Term Usage Trend" else "장기 사용 추세") {
        Text(
            if (isEn) "Aggregated by calendar dates to allow day-of-week comparisons." else "이 장기 그래프만 요일 비교를 위해 달력 날짜 단위로 집계합니다.",
            fontSize = DigitsTextSize.tiny,
            color = MaterialTheme.colorScheme.outline
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (isEn) "Measured on ${periodUsage.size} of last ${selectedDays} days" else "최근 ${selectedDays}일 중 ${periodUsage.size}일 측정",
                fontSize = DigitsTextSize.caption,
                color = MaterialTheme.colorScheme.outline
            )
            Box {
                TextButton(onClick = { periodMenuExpanded = true }) {
                    Text(periods.first { it.first == selectedDays }.second, fontSize = DigitsTextSize.caption)
                    Icon(
                        Icons.Rounded.ArrowDropDown,
                        contentDescription = if (isEn) "Select trend period" else UiTranslator.translate("추세 기간 선택"),
                        modifier = Modifier.size(16.dp)
                    )
                }
                DropdownMenu(
                    expanded = periodMenuExpanded,
                    onDismissRequest = { periodMenuExpanded = false }
                ) {
                    periods.forEach { (days, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                selectedDays = days
                                periodMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }
        Text(trendText, fontSize = DigitsTextSize.label, color = MaterialTheme.colorScheme.primary)
        CompactBarChart(
            values = weekdayAverages,
            barColor = MaterialTheme.colorScheme.primary,
            contentDescription = UiTranslator.translate("요일별 평균 앱 사용량 그래프")
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            weekdayLabels.forEach { label ->
                Text(label, fontSize = DigitsTextSize.micro, color = MaterialTheme.colorScheme.outline)
            }
        }
        if (busiestWeekday != null && weekdayAverages[busiestWeekday] > 0f) {
            Text(
                if (isEn) "Peak average usage on ${weekdayLabels[busiestWeekday]} · " +
                    formatInsightDuration((weekdayAverages[busiestWeekday] * 60_000).toLong()) + "."
                else "평균 사용이 가장 많은 요일은 ${weekdayLabels[busiestWeekday]}요일 · " +
                    formatInsightDuration((weekdayAverages[busiestWeekday] * 60_000).toLong()) + "입니다.",
                fontSize = DigitsTextSize.caption,
                fontWeight = FontWeight.Medium
            )
        }
        val today = insights.dailyUsage.lastOrNull { it.isToday }
        if (today != null) {
            Text(if (isEn) "Today ${formatInsightDuration(today.usageMillis)}" else "오늘 ${formatInsightDuration(today.usageMillis)}", fontSize = DigitsTextSize.caption, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun InsightCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = DigitsShape.md
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(title, fontSize = DigitsTextSize.label, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.outline)
            content()
        }
    }
}

@Composable
private fun CompactBarChart(
    values: List<Float>,
    barColor: Color,
    contentDescription: String,
    warningThreshold: Float? = null
) {
    val safeValues = values.map { it.coerceAtLeast(0f) }
    val maximum = (safeValues.maxOrNull() ?: 0f).coerceAtLeast(1f)
    val baselineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(82.dp)
            .semantics { this.contentDescription = contentDescription }
    ) {
        if (safeValues.isEmpty()) return@Canvas
        val gap = 2.dp.toPx()
        val barWidth = ((size.width - gap * (safeValues.size - 1)) / safeValues.size)
            .coerceAtLeast(1f)
        drawLine(
            color = baselineColor,
            start = Offset(0f, size.height),
            end = Offset(size.width, size.height),
            strokeWidth = 1.dp.toPx()
        )

        safeValues.forEachIndexed { index, value ->
            val barHeight = if (value <= 0f) 1.dp.toPx() else (value / maximum) * size.height
            val color = if (warningThreshold != null && value >= warningThreshold) {
                ScoreOrange
            } else {
                barColor
            }
            drawRect(
                color = color.copy(alpha = if (value <= 0f) 0.15f else 0.85f),
                topLeft = Offset(index * (barWidth + gap), size.height - barHeight),
                size = Size(barWidth, barHeight)
            )
        }
    }
}

@Composable
private fun RollingHourlyAxisLabels(windowStartMillis: Long, windowEndMillis: Long) {
    val hourFormat = remember { java.text.SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val edgeFormat = remember { java.text.SimpleDateFormat("MM/dd HH:mm", Locale.getDefault()) }
    val labels = listOf(0, 12, 24).map { offset ->
        val timestamp = if (offset == 24) {
            windowEndMillis
        } else {
            windowStartMillis + offset * 60 * 60_000L
        }
        (if (offset == 0 || offset == 24) edgeFormat else hourFormat).format(Date(timestamp))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        labels.forEach { label ->
            Text(label, fontSize = DigitsTextSize.micro, color = MaterialTheme.colorScheme.outline)
        }
    }
}

private fun rollingHourLabel(windowStartMillis: Long, bucket: Int): String {
    val format = java.text.SimpleDateFormat("MM/dd HH:mm", Locale.getDefault())
    val start = windowStartMillis + bucket.coerceIn(0, 23) * 60 * 60_000L
    return "${format.format(Date(start))}–${format.format(Date(start + 60 * 60_000L))}"
}

private fun formatInsightDuration(millis: Long): String {
    val safeMillis = millis.coerceAtLeast(0L)
    val minutes = safeMillis / 60_000L
    return when {
        minutes > 0 -> "${minutes}min"
        safeMillis > 0 -> "${(safeMillis / 1_000L).coerceAtLeast(1)}s"
        else -> "0min"
    }
}

/** 앱 목록 화면의 4단계 세그먼트 버튼과 같은 색을 씁니다. */
@Composable
internal fun appGradeColor(grade: com.digitscore.app.model.AppGrade): Color =
    com.digitscore.app.ui.theme.gradeAccentColor(grade)

@Composable
private fun appRatingColor(category: AppCategoryType): Color = when (category.canonical) {
    AppCategoryType.EXEMPT -> com.digitscore.app.ui.theme.gradeAccentColor(com.digitscore.app.model.AppGrade.TOOL)
    AppCategoryType.NEUTRAL -> MaterialTheme.colorScheme.outline
    AppCategoryType.DISTRACTING -> com.digitscore.app.ui.theme.gradeAccentColor(com.digitscore.app.model.AppGrade.LIMIT)
    else -> MaterialTheme.colorScheme.outline
}

@Composable
private fun TopNavActionItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(36.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onBackground
        )
    }
}



/** 설명을 본문에 늘어놓지 않고 "?"를 눌렀을 때만 보여 줍니다. */
@Composable
internal fun InlineHelp(title: String, body: String) {
    var open by remember { mutableStateOf(false) }
    val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(LocalContext.current) == com.digitscore.app.i18n.AppLocale.ENGLISH
    IconButton(onClick = { open = true }, modifier = Modifier.size(24.dp)) {
        Icon(
            imageVector = Icons.Rounded.HelpOutline,
            contentDescription = title,
            modifier = Modifier.size(14.dp),
            tint = MaterialTheme.colorScheme.outline
        )
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title, fontWeight = FontWeight.Bold, fontSize = DigitsTextSize.title) },
            text = { Text(body, fontSize = DigitsTextSize.body, lineHeight = 20.sp) },
            confirmButton = { TextButton(onClick = { open = false }) { Text(if (isEn) "OK" else "확인") } }
        )
    }
}


/** 오늘 목표 링 하나: 가운데 현재 값, 아래 목표. 누르면 그 목표 상세. */
@Composable
private fun GoalRing(
    progress: Float,
    color: Color,
    value: String,
    label: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    Column(
        modifier = modifier
            .tapWithoutDrag(onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier.weight(1f, fill = false).aspectRatio(1f).heightIn(max = 76.dp),
            contentAlignment = Alignment.Center
        ) {
            val stroke = (maxWidth.value * 0.11f).coerceIn(5f, 8f).dp
            Canvas(modifier = Modifier.fillMaxSize().padding(stroke / 2)) {
                drawArc(track, -90f, 360f, false, style = Stroke(stroke.toPx()))
                if (progress > 0f) drawArc(color, -90f, 360f * progress, false, style = Stroke(stroke.toPx(), cap = StrokeCap.Round))
            }
            Text(value, fontSize = DigitsTextSize.headline, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        }
        Text(label, fontSize = DigitsTextSize.label, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2,
            textAlign = TextAlign.Center, lineHeight = 15.sp, overflow = TextOverflow.Ellipsis)
    }
}


/** 코어 지수 안내 (홈 첫 화면과 그래프 ? 단추). */
@Composable
private fun CoreIndexHelpDialog(isEn: Boolean, onDismiss: () -> Unit) {
        AlertDialog(
            onDismissRequest = { onDismiss() },
            title = {
                Text(
                    text = if (isEn) "About the Core Index" else "코어 지수 안내",
                    fontWeight = FontWeight.Bold,
                    fontSize = DigitsTextSize.title
                )
            },
            text = {
                Text(
                    text = if (isEn) {
                        "Your phone-use balance from 1 to 99. It drops while you use the phone and recovers while the screen is off. It never resets at midnight.\n\n" +
                        "• Managed apps lower it faster, more so after 30min in a row.\n" +
                        "• Stable 80+ · Fair 60–79 · Caution 40–59 · Rest below 40"
                    } else {
                        "폰 사용 균형을 1~99로 나타냅니다. 화면을 쓰면 내려가고, 끄고 쉬면 올라갑니다. 자정에 초기화되지 않습니다.\n\n" +
                        "• 관리 앱은 더 빨리 내려가고, 30min 넘게 이어 쓰면 더 빨라집니다.\n" +
                        "• 안정 80 이상 · 보통 60~79 · 주의 40~59 · 휴식 필요 40 미만"
                    },
                    fontSize = DigitsTextSize.body,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { onDismiss() }) {
                    Text(if (isEn) "OK" else "확인")
                }
            }
        )
}

/**
 * 홈 첫 화면 한 장: 위 1/2 큰 전원 버튼 게이지, 가운데 1/4 최근 24시간 그래프, 아래 1/4 오늘 목표 링.
 * [height]는 화면(목록) 높이입니다. 게이지와 그래프 카드는 자리만 잡고(누르기·화면 읽기 담당),
 * 그림은 위에 겹친 [HomeMorphLayer]가 그려 위로 밀 때 작은 머리줄로 이어서 줄어듭니다.
 * [progress]는 위로 민 정도(0 = 처음, 1 = 펼침)입니다.
 */
@Composable
private fun HomeFirstPage(
    height: androidx.compose.ui.unit.Dp,
    score: Int,
    grade: ScoreTier,
    rollingScore: RollingScoreDetail?,
    usualDiff: Int?,
    benchmarkDiff: Int?,
    benchmarkTable: com.digitscore.app.data.benchmark.BenchmarkTable?,
    restGainPoints: Int?,
    progress: () -> Float,
    anchors: HomeMorphAnchors,
    chartScroll: androidx.compose.runtime.MutableFloatState,
    onScoreDetailClick: () -> Unit,
    onTrendDetailClick: () -> Unit,
    goals: @Composable () -> Unit,
    onSwipeHintClick: () -> Unit
) {
    val context = LocalContext.current
    val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
    val gradeText = context.localizedGrade(grade)
    var showHelp by remember { mutableStateOf(false) }
    val estimated = benchmarkTable?.isEstimate == true
    // 게이지·그래프가 아닌 것들은 밀기 시작하면 빨리 흐려집니다.
    val fadeOut: androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit = { alpha = (1f - progress() * 1.8f).coerceIn(0f, 1f) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .onGloballyPositioned { anchors.page = it; anchors.update() },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // ---- 위 1/2: 지수 ----
        Box(modifier = Modifier.fillMaxWidth().weight(2f)) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                // 아래 상태 줄 자리만 빼고 남는 높이 안에서 가장 크게
                val gaugeSize = minOf(maxWidth * 0.8f, maxHeight - 40.dp).coerceAtLeast(120.dp)
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val compare = buildList {
                        when {
                            restGainPoints != null -> add((if (isEn) "+${restGainPoints}P while resting" else "쉬는 동안 +${restGainPoints}P") to 1)
                            usualDiff != null -> add(signedLine(usualDiff, if (isEn) "vs usual" else "평소보다", isEn, prefix = !isEn) to usualDiff)
                        }
                        benchmarkDiff?.let {
                            add(signedLine(it, if (estimated) (if (isEn) "vs est. avg" else "추정 평균") else (if (isEn) "vs others" else "사용자 평균"), isEn, prefix = !isEn) to it)
                        }
                    }
                    val flowText = when {
                        (rollingScore?.continuousUsageMinutes ?: 0L) > 0L ->
                            if (isEn) "Continuous ${rollingScore?.continuousUsageMinutes}min" else "현재 연속 ${rollingScore?.continuousUsageMinutes}min"
                        rollingScore?.flow == ScoreFlow.RECOVERING -> if (isEn) "Resting" else "회복 중"
                        rollingScore?.flow == ScoreFlow.CALIBRATING -> if (isEn) "Calibrating" else "보정 중"
                        else -> if (isEn) "Steady" else "유지 중"
                    }
                    // 게이지 자리(그림은 HomeMorphLayer). 누르면 지수 상세.
                    Box(
                        modifier = Modifier
                            .size(gaugeSize)
                            .homeAnchor(anchors, HomeMorphAnchors.GAUGE)
                            .clearAndSetSemantics {
                                contentDescription = (if (isEn) "Core Index $score, $gradeText, $flowText. " else "코어 지수 $score, $gradeText, $flowText. ") +
                                    compare.joinToString(". ") { it.first }
                            }
                            .tapWithoutDrag(onClick = onScoreDetailClick)
                    )
                    // 상태와 비교를 한 줄 알약으로
                    // 게이지 바로 아래라 게이지 안쪽 빈 곳으로 비쳐 보이지 않게 가장 먼저 사라집니다.
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tile.copy(alpha = 0.7f),
                        modifier = Modifier
                            .graphicsLayer { alpha = (1f - progress() * 8f).coerceIn(0f, 1f) }
                            .tapWithoutDrag(onClick = onScoreDetailClick)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(flowText, fontSize = DigitsTextSize.body, fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary, maxLines = 1)
                            compare.forEach { (text, sign) ->
                                Text("·", fontSize = DigitsTextSize.body, color = MaterialTheme.colorScheme.outline)
                                Text(text, fontSize = DigitsTextSize.body, fontWeight = FontWeight.Medium, maxLines = 1,
                                    color = when { sign > 0 -> ScoreGreenText; sign < 0 -> ScoreRedText; else -> MaterialTheme.colorScheme.outline })
                            }
                        }
                    }
                }
            }
            // 오른쪽 위: 안내 · 공유
            Row(modifier = Modifier.align(Alignment.TopEnd).graphicsLayer(fadeOut)) {
                IconButton(onClick = { showHelp = true }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.HelpOutline, contentDescription = if (isEn) "About the Core Index" else "코어 지수 안내",
                        modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.outline)
                }
                IconButton(onClick = {
                    val reward = com.digitscore.app.data.DailyGoalStore.getRewardState(context)
                    com.digitscore.app.share.IndexShareCard.share(
                        context,
                        com.digitscore.app.share.IndexShareCard.Content(
                            score = score, tierName = gradeText, salamanderStage = reward.salamanderStage,
                            streakDays = reward.currentStreak, isEn = isEn, dateText = com.digitscore.app.share.IndexShareCard.today(isEn)
                        )
                    )
                }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.Share, contentDescription = if (isEn) "Share Core Index" else "코어 지수 공유",
                        modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.outline)
                }
            }
        }

        // ---- 가운데 1/4: 최근 24시간 그래프 (자리와 '상세' 누르기만. 그림은 HomeMorphLayer) ----
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .homeAnchor(anchors, HomeMorphAnchors.CARD)
                .graphicsLayer { alpha = if (anchors.ready) 0f else 1f }
        ) {
            HomeChartCardContent(isEn = isEn, benchmark = benchmarkTable, onDetailClick = onTrendDetailClick) {
                // 그래프 자리: 옆으로 끌면 넘기고 누르면 통계(그림은 위 층이 같은 넘김 값으로 그림)
                Spacer(
                    Modifier.fillMaxWidth().weight(1f)
                        .homeAnchor(anchors, HomeMorphAnchors.CHART)
                        .homeChartGestures(chartScroll, onTap = onTrendDetailClick)
                )
            }
        }

        // ---- 아래 1/4: 오늘 목표 ----
        Box(modifier = Modifier.fillMaxWidth().weight(1f).graphicsLayer(fadeOut)) { goals() }

        // 위로 밀어 더 보기
        Row(
            modifier = Modifier.fillMaxWidth().graphicsLayer(fadeOut).clickable(onClick = onSwipeHintClick).padding(bottom = 2.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.outline)
            Text(if (isEn) "Swipe up for more" else "위로 밀어 더 보기", fontSize = DigitsTextSize.label, color = MaterialTheme.colorScheme.outline)
        }
    }

    if (showHelp) CoreIndexHelpDialog(isEn = isEn, onDismiss = { showHelp = false })
}

/** 홈 카드 제목 한 줄: 제목 · (안내 ?) · 오른쪽 '상세 >'. 홈의 모든 카드가 같은 모양을 씁니다. */
@Composable
private fun HomeSectionTitle(
    title: String,
    onDetailClick: (() -> Unit)?,
    isEn: Boolean,
    onHelpClick: (() -> Unit)? = null,
    helpDescription: String? = null,
    showDetail: Boolean = true
) {
    Row(modifier = Modifier.fillMaxWidth().heightIn(min = 28.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontSize = DigitsTextSize.emphasis, fontWeight = FontWeight.Bold, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (onHelpClick != null) {
                IconButton(onClick = onHelpClick, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.HelpOutline, contentDescription = helpDescription, modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.outline)
                }
            }
        }
        if (showDetail) com.digitscore.app.ui.components.MoreLink(text = if (isEn) "Details" else "상세", onClick = onDetailClick)
    }
}

/** 최근 24시간 카드 속: 제목 줄 · 그래프 자리([chart]) · 범례. 처음 화면과 겹친 층이 같은 배치를 씁니다. */
@Composable
private fun HomeChartCardContent(
    isEn: Boolean,
    benchmark: com.digitscore.app.data.benchmark.BenchmarkTable?,
    onDetailClick: (() -> Unit)?,
    chart: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        HomeSectionTitle(title = if (isEn) "Last 24 hours" else "최근 24시간", onDetailClick = onDetailClick, isEn = isEn)
        chart()
        ChartLegendRow(isEn = isEn, benchmark = benchmark)
    }
}

/** 홈 최근 24시간 그래프는 화면 폭의 이 배만큼 그려 옆으로 넘겨 봅니다(가장 최근이 오른쪽 끝). */
private const val HOME_CHART_WIDTH_RATIO = 2.2f

/**
 * 홈 그래프 자리(처음 화면·머리줄)의 손가락 처리: 옆으로 끌면 [fraction]을 바꿔 그래프를 넘기고,
 * 위아래 끌기는 목록에 그대로 두며, 움직이지 않고 누르면 [onTap].
 */
private fun Modifier.homeChartGestures(
    fraction: androidx.compose.runtime.MutableFloatState,
    onTap: () -> Unit
): Modifier = composed {
    var widthPx by remember { mutableStateOf(1f) }
    val state = androidx.compose.foundation.gestures.rememberScrollableState { delta ->
        val extra = widthPx * (HOME_CHART_WIDTH_RATIO - 1f)
        if (extra <= 0f) return@rememberScrollableState 0f
        val old = fraction.floatValue
        // 손가락을 오른쪽으로 끌면(delta > 0) 더 이전 시간이 보입니다.
        val new = (old + delta / extra).coerceIn(0f, 1f)
        fraction.floatValue = new
        (new - old) * extra
    }
    this
        .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
        .scrollable(state, androidx.compose.foundation.gestures.Orientation.Horizontal)
        .tapWithoutDrag(onClick = onTap)
}

/** 처음 화면에서 게이지·그래프 자리의 위치(첫 화면 기준). 겹친 층이 이 자리에서 머리줄로 옮겨 그립니다. */
@androidx.compose.runtime.Stable
private class HomeMorphAnchors {
    var page: androidx.compose.ui.layout.LayoutCoordinates? = null
    private val parts = HashMap<String, androidx.compose.ui.layout.LayoutCoordinates>()
    var gauge by mutableStateOf<androidx.compose.ui.geometry.Rect?>(null)
        private set
    var card by mutableStateOf<androidx.compose.ui.geometry.Rect?>(null)
        private set
    var chart by mutableStateOf<androidx.compose.ui.geometry.Rect?>(null)
        private set
    val ready: Boolean get() = gauge != null && card != null && chart != null

    fun put(key: String, coordinates: androidx.compose.ui.layout.LayoutCoordinates) {
        parts[key] = coordinates
        update()
    }

    fun update() {
        val p = page?.takeIf { it.isAttached } ?: return
        fun rel(key: String) = parts[key]?.takeIf { it.isAttached }?.let { p.localBoundingBoxOf(it, clipBounds = false) }
        rel(GAUGE)?.let { gauge = it }
        rel(CARD)?.let { card = it }
        rel(CHART)?.let { chart = it }
    }

    companion object {
        const val GAUGE = "gauge"
        const val CARD = "card"
        const val CHART = "chart"
    }
}

private fun Modifier.homeAnchor(anchors: HomeMorphAnchors, key: String): Modifier =
    onGloballyPositioned { anchors.put(key, it) }

/** 자식을 [rect](부모 기준 픽셀) 자리·크기로 놓습니다. 위치는 그리기 직전 단계에서 읽어 다시 구성하지 않습니다. */
private fun Modifier.placeAt(rect: () -> androidx.compose.ui.geometry.Rect): Modifier = layout { measurable, constraints ->
    val r = rect()
    val placeable = measurable.measure(
        androidx.compose.ui.unit.Constraints.fixed(r.width.roundToInt().coerceAtLeast(0), r.height.roundToInt().coerceAtLeast(0))
    )
    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(r.left.roundToInt(), r.top.roundToInt()) }
}

/** 위로 밀거나 손을 뗐을 때 처음 화면(0) 또는 펼친 화면(작은 머리줄)으로 감속 곡선을 따라 이어 갑니다. */
private suspend fun homeSnapTo(
    state: androidx.compose.foundation.lazy.LazyListState,
    pageIndex: Int,
    collapsedOffsetPx: Int,
    collapsed: Boolean
) {
    val spec = androidx.compose.animation.core.tween<Float>(
        durationMillis = 320,
        easing = androidx.compose.animation.core.FastOutSlowInEasing
    )
    val index = state.firstVisibleItemIndex
    when {
        index < pageIndex -> state.animateScrollToItem(if (collapsed) pageIndex + 1 else pageIndex, 0)
        index == pageIndex -> {
            val target = if (collapsed) collapsedOffsetPx else 0
            state.animateScrollBy((target - state.firstVisibleItemScrollOffset).toFloat(), spec)
        }
        collapsed -> if (index != pageIndex + 1 || state.firstVisibleItemScrollOffset != 0) state.animateScrollToItem(pageIndex + 1, 0)
        else -> {
            // 아래 내용에서 머리줄을 누르면: 펼친 자리로 옮긴 뒤 처음 화면까지 이어서 펼칩니다.
            state.scrollToItem(pageIndex + 1, 0)
            state.animateScrollBy(-collapsedOffsetPx.toFloat(), spec)
        }
    }
}

private fun signedLine(diff: Int, label: String, isEn: Boolean, prefix: Boolean): String {
    val value = when {
        diff > 0 -> "+${diff}P"
        diff < 0 -> "${diff}P"
        else -> if (isEn) "±0P" else "±0P"
    }
    return if (prefix) "$label $value" else "$value $label"
}

/** 그래프 범례: 내 지수 · 목표 지수 · 평균(또는 추정 평균) · 보통 범위. 통계 화면과 같은 표기. */
@Composable
internal fun ChartLegendRow(isEn: Boolean, benchmark: com.digitscore.app.data.benchmark.BenchmarkTable?) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        LegendSwatch(isEn, if (isEn) "Me" else "내 지수") { Box(Modifier.width(10.dp).height(2.dp).background(ScoreGreen)) }
        LegendSwatch(isEn, if (isEn) "Goal" else "목표 지수") { Box(Modifier.width(10.dp).height(1.5.dp).background(BenchmarkChartStyle.goalColor)) }
        if (benchmark != null) {
            LegendSwatch(isEn, com.digitscore.app.ui.components.benchmarkLabel(benchmark, isEn)) {
                Box(Modifier.width(10.dp).height(1.5.dp).background(BenchmarkChartStyle.averageColor))
            }
            LegendSwatch(isEn, if (isEn) "Normal range" else "보통 범위") {
                Box(Modifier.width(10.dp).height(8.dp).background(BenchmarkChartStyle.bandColor.copy(alpha = 0.4f)))
            }
        }
    }
}

@Composable
private fun LegendSwatch(isEn: Boolean, label: String, swatch: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        swatch()
        Text(label, fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.outline, maxLines = 1)
    }
}

/**
 * 처음 화면의 게이지와 그래프 카드를 그리는 겹친 층. 위로 민 정도([progress])에 따라
 * 처음 자리에서 위 1/4 머리줄(왼쪽 작은 게이지 · 오른쪽 작은 그래프) 자리로 크기와 위치가 이어서 바뀝니다.
 * 누르기는 받지 않습니다(아래 목록의 자리가 받음). 화면 읽기도 목록 쪽이 맡습니다.
 */
@Composable
private fun HomeMorphLayer(
    anchors: HomeMorphAnchors,
    progress: () -> Float,
    firstPageTop: () -> Float,
    listPaddingPx: Float,
    bandHeightPx: Float,
    collapsedOffsetPx: Float,
    score: Int,
    grade: ScoreTier,
    celebrate: Boolean,
    samples: List<CoreIndexSampleEntity>,
    goalScore: Int,
    benchmarkTable: com.digitscore.app.data.benchmark.BenchmarkTable?,
    chartScroll: () -> Float
) {
    val gaugeStart = anchors.gauge ?: return
    val cardStart = anchors.card ?: return
    val chartStart = anchors.chart ?: return
    val context = LocalContext.current
    val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
    val isTrackingLive by com.digitscore.app.data.ScoreRepository.isServiceRunning.collectAsState()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val d8 = with(density) { 8.dp.toPx() }
    val d10 = with(density) { 10.dp.toPx() }
    val d12 = with(density) { 12.dp.toPx() }
    val background = MaterialTheme.colorScheme.background
    val cardColor = MaterialTheme.colorScheme.surfaceVariant
    val benchmarkCellFor = benchmarkTable?.let { t -> { date: java.time.LocalDate -> t.cellFor(com.digitscore.app.data.benchmark.DayType.of(date)) } }
    val showFullChart by remember { derivedStateOf { progress() < 0.7f } }
    val showCompactChart by remember { derivedStateOf { progress() > 0.3f } }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().clearAndSetSemantics { }) {
        val width = constraints.maxWidth.toFloat()
        // 펼친 화면의 머리줄 자리
        val cardEnd = androidx.compose.ui.geometry.Rect(listPaddingPx, 0f, width - listPaddingPx, bandHeightPx - d8)
        val gaugeEndSize = cardEnd.height - 2 * d8
        val gaugeEnd = androidx.compose.ui.geometry.Rect(cardEnd.left + d12, d8, cardEnd.left + d12 + gaugeEndSize, d8 + gaugeEndSize)
        val chartEnd = androidx.compose.ui.geometry.Rect(gaugeEnd.right + d10, d8, cardEnd.right - d12, cardEnd.bottom - d8)
        fun t() = progress().coerceIn(0f, 1f)
        // 처음 화면 안에서 민 만큼은 되돌려, 게이지·그래프가 목록과 함께 밀려 올라가지 않고 제자리에서 머리줄로 곧게 옮겨 가게 합니다.
        fun live(r: androidx.compose.ui.geometry.Rect) = r.translate(listPaddingPx, firstPageTop() + t() * collapsedOffsetPx)
        fun now(start: androidx.compose.ui.geometry.Rect, end: androidx.compose.ui.geometry.Rect) =
            androidx.compose.ui.geometry.lerp(live(start), end, t())

        // 펼친 뒤 아래 내용이 머리줄 밑으로 지나갈 때 가려 주는 바탕
        Box(
            Modifier
                .placeAt { androidx.compose.ui.geometry.Rect(0f, 0f, width, bandHeightPx) }
                .graphicsLayer { alpha = ((t() - 0.9f) / 0.1f).coerceIn(0f, 1f) }
                .background(background)
        )
        // 카드 바탕: 그래프 카드 → 머리줄 카드
        Box(
            Modifier
                .placeAt { now(cardStart, cardEnd) }
                .clip(DigitsShape.lg)
                .background(cardColor)
        ) {
            // 제목·범례는 처음 크기 그대로 두고(잘림) 밀기 시작하면 흐려집니다.
            Box(
                Modifier
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .requiredSize(with(density) { cardStart.width.toDp() }, with(density) { cardStart.height.toDp() })
                    .graphicsLayer { alpha = (1f - t() * 2.5f).coerceIn(0f, 1f) }
            ) {
                HomeChartCardContent(isEn = isEn, benchmark = benchmarkTable, onDetailClick = null) {
                    Spacer(Modifier.fillMaxWidth().weight(1f))
                }
            }
        }
        // 그래프: 자세한 그래프 → 작은 그래프로 겹쳐 바뀜
        Box(Modifier.placeAt { now(chartStart, chartEnd) }) {
            if (showFullChart) {
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = (1f - (t() - 0.3f) / 0.4f).coerceIn(0f, 1f) }) {
                    CoreIndexSparklineContent(
                        currentScore = score, samples = samples, isEn = isEn, isTrackingLive = isTrackingLive,
                        modifier = Modifier.fillMaxSize(), goalScore = goalScore, benchmarkCellFor = benchmarkCellFor,
                        scrollFraction = chartScroll
                    )
                }
            }
            if (showCompactChart) {
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = ((t() - 0.3f) / 0.4f).coerceIn(0f, 1f) }) {
                    CoreIndexSparklineContent(
                        currentScore = score, samples = samples, isEn = isEn, isTrackingLive = isTrackingLive,
                        modifier = Modifier.fillMaxSize(), goalScore = goalScore, benchmarkCellFor = benchmarkCellFor,
                        compact = true, scrollFraction = chartScroll
                    )
                }
            }
        }
        // 전원 버튼 게이지: 처음 크기로 그리고 크기·위치만 옮깁니다(같은 그림이 줄어듦).
        Box(
            Modifier
                .placeAt { androidx.compose.ui.geometry.Rect(0f, 0f, gaugeStart.width, gaugeStart.height) }
                .graphicsLayer {
                    val r = now(gaugeStart, gaugeEnd)
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                    translationX = r.left
                    translationY = r.top
                    val scale = if (gaugeStart.width > 0f) r.width / gaugeStart.width else 1f
                    scaleX = scale
                    scaleY = scale
                }
        ) {
            com.digitscore.app.ui.components.CoreIndexGaugeLarge(
                score = score,
                grade = context.localizedGrade(grade),
                size = with(density) { gaugeStart.width.toDp() },
                celebrate = celebrate
            )
        }
    }
}

/** 펼친 화면 첫 줄: 이대로면 몇 P (기존 히어로 아래 안내 줄). */
@Composable
private fun HomeAdviceLine(guidance: CoreIndexGuidance?, onClick: () -> Unit) {
    val context = LocalContext.current
    val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
    val text = guidance?.let { guidanceRecommendationText(it) }
        ?: if (isEn) "Your Core Index is holding steady." else "코어 지수가 안정적으로 유지되고 있습니다."
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = DigitsShape.lg,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Text(text, fontSize = DigitsTextSize.bodyLarge, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f), maxLines = 2)
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.outline)
        }
    }
}

/** 평균과 비교: 관리 앱 시간과 잠금 해제를 평균(또는 추정 평균)과 견줍니다. 순위·백분위는 없습니다. */
@Composable
private fun HomeBenchmarkCard(table: com.digitscore.app.data.benchmark.BenchmarkTable, managedMinutes: Double, unlocks: Int) {
    val context = LocalContext.current
    val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
    val cell = com.digitscore.app.ui.components.benchmarkTodayCell(table) ?: return
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = DigitsShape.lg,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HomeSectionTitle(
                title = com.digitscore.app.ui.components.benchmarkLabel(table, isEn).let { label ->
                    if (isEn) "Compared with ${label.replaceFirstChar { it.lowercase() }}" else "${label}과 비교"
                },
                onDetailClick = null,
                isEn = isEn,
                showDetail = false
            )
            HomeCompareRow(
                label = if (isEn) "Managed apps" else "관리 앱",
                value = formatInsightDuration((managedMinutes * 60_000).toLong())
            ) {
                com.digitscore.app.ui.components.BenchmarkAverageLine(
                    mine = managedMinutes, stat = cell.managedMinutes,
                    format = { formatInsightDuration((it * 60_000).toLong()) }, estimate = table.isEstimate
                )
            }
            HomeCompareRow(
                label = if (isEn) "Unlocks" else "잠금 해제",
                value = com.digitscore.app.i18n.formatCountSmallUnit(unlocks).text
            ) {
                com.digitscore.app.ui.components.BenchmarkAverageLine(
                    mine = unlocks.toDouble(), stat = cell.unlocks,
                    format = { com.digitscore.app.i18n.formatCountSmallUnit(kotlin.math.round(it).toInt()).text }, estimate = table.isEstimate
                )
            }
            if (table.isEstimate) {
                Text(
                    if (isEn) "Estimated from typical usage until 5 or more people join." else "참여자가 5명 모이기 전까지는 일반적인 사용량으로 계산한 추정값입니다.",
                    fontSize = DigitsTextSize.caption, lineHeight = 15.sp, color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

/** 비교 카드 한 항목: 왼쪽 항목 이름, 오른쪽 내 값(굵게), 아래 줄에 평균. */
@Composable
private fun HomeCompareRow(label: String, value: String, average: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = DigitsTextSize.bodyLarge, modifier = Modifier.weight(1f))
            Text(value, fontSize = DigitsTextSize.bodyLarge, fontWeight = FontWeight.Bold)
        }
        average()
    }
}
