@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package cn.aust.mytimetable

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
// ---- Material 3 Expressive（官方风实验版）独立子包：仅在 uiStyle == UI_STYLE_EXPRESSIVE 时参与渲染 ----
import cn.aust.mytimetable.expressive.DEFAULT_EXPRESSIVE_DYNAMIC_COLOR
import cn.aust.mytimetable.expressive.DEFAULT_UI_STYLE
import cn.aust.mytimetable.expressive.ExpressiveActionItem
import cn.aust.mytimetable.expressive.ExpressiveChoiceItem
import cn.aust.mytimetable.expressive.ExpressiveCollapsedNavDot
import cn.aust.mytimetable.expressive.ExpressiveMotion
import cn.aust.mytimetable.expressive.ExpressiveNavDock
import cn.aust.mytimetable.expressive.ExpressiveNavItem
import cn.aust.mytimetable.expressive.ExpressiveNavigationRail
import cn.aust.mytimetable.expressive.ExpressivePresetItem
import cn.aust.mytimetable.expressive.ExpressiveSegmentedGroup
import cn.aust.mytimetable.expressive.ExpressiveSwitchItem
import cn.aust.mytimetable.expressive.ExpressiveTimetablePage
import cn.aust.mytimetable.expressive.PREF_EXPRESSIVE_DEFAULT_APPLIED
import cn.aust.mytimetable.expressive.PREF_EXPRESSIVE_DYNAMIC_COLOR
import cn.aust.mytimetable.expressive.UI_STYLE_EXPRESSIVE
import cn.aust.mytimetable.expressive.expressiveNavBottomClearance
import cn.aust.mytimetable.expressive.expressiveTimetableClearance
import cn.aust.mytimetable.expressive.expressiveTimelineGridMetrics
import cn.aust.mytimetable.expressive.shouldUseExpressiveFloatingNav
import cn.aust.mytimetable.expressive.supportsDynamicColor
import cn.aust.mytimetable.school.SchoolCourse
import cn.aust.mytimetable.school.SchoolViewModel
import cn.aust.mytimetable.school.WeekPreview
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private enum class AppTab(
    val label: String,
    val outlinedIcon: ImageVector,
    val filledIcon: ImageVector,
) {
    TIMETABLE("课表", AppIcons.CalendarMonth, AppIcons.CalendarMonthFilled),
    GRADES("成绩", AppIcons.GradesOutlined, AppIcons.GradesFilled),
    FREE_ROOMS("空教室", AppIcons.RoomOutlined, AppIcons.RoomFilled),
    EXAMS("考试", AppIcons.ExamOutlined, AppIcons.ExamFilled),
    SECOND_CLASS("二课", AppIcons.SecondClassOutlined, AppIcons.SecondClassFilled),
}

// 「一屏看完 08:00—21:00」的门槛：扣掉底栏避让后只要还有 380dp，就压进一屏不再滚动。
// 旧值 500dp 会把常见手机（含悬浮胶囊）逼进滚动模式，导致 19:20—21:00 晚课被胶囊压住。
private val MIN_COMFORT_GRID_HEIGHT = 380.dp
private val SCROLL_COMFORT_GRID_HEIGHT = 540.dp

/** 时间轴整点刻度数：08:00—21:00 的 13 个整点（13:00 落在压缩后的午休带里不画）。 */
internal val TIMELINE_HOUR_MARKS: Int get() = TIMELINE_HOUR_LABELS.size

@Composable
fun TimetableHome(model: SchoolViewModel) {
    val prefs = LocalContext.current.getSharedPreferences("appearance", Context.MODE_PRIVATE)
    var mode by rememberSaveable { mutableStateOf(prefs.getString("mode", "system") ?: "system") }
    var uiStyle by rememberSaveable {
        // 新测试版本把 Expressive 定为默认风格：老安装的 ui_style 早已写成 "m3"，
        // 单纯改默认值对它们无效，所以首次运行本版本做一次迁移。
        // 只有「存的仍是旧默认值 m3」才切换；用户手动选过 classic、或已迁移过，则原样保留。
        val stored = prefs.getString("ui_style", DEFAULT_UI_STYLE) ?: DEFAULT_UI_STYLE
        if (!prefs.getBoolean(PREF_EXPRESSIVE_DEFAULT_APPLIED, false)) {
            val next = if (stored == UI_STYLE_M3) DEFAULT_UI_STYLE else stored
            prefs.edit()
                .putString("ui_style", next)
                .putBoolean(PREF_EXPRESSIVE_DEFAULT_APPLIED, true)
                .apply()
            mutableStateOf(next)
        } else {
            mutableStateOf(stored)
        }
    }
    var navStyle by rememberSaveable { mutableStateOf(prefs.getString("nav_style", NAV_STYLE_AUTO) ?: NAV_STYLE_AUTO) }
    // Material You 壁纸动态取色：独立的 appearance 首选项，默认开启（不进入备份白名单）。
    var expressiveDynamicColor by rememberSaveable {
        mutableStateOf(
            prefs.getBoolean(PREF_EXPRESSIVE_DYNAMIC_COLOR, DEFAULT_EXPRESSIVE_DYNAMIC_COLOR),
        )
    }
    var liveBlur by rememberSaveable {
        val defaultBlur = defaultLiveBlurEnabled()
        mutableStateOf(
            if (prefs.contains("live_blur")) prefs.getBoolean("live_blur", defaultBlur) else defaultBlur,
        )
    }
    // 主题预设配色（仅 Expressive 生效；原两套皮肤仍走各自固定色板）
    var colorPreset by rememberSaveable {
        mutableStateOf(prefs.getString(PREF_COLOR_PRESET, DEFAULT_COLOR_PRESET) ?: DEFAULT_COLOR_PRESET)
    }
    // 课表字号倍率（三套皮肤通用，纯显示层）
    var timetableFontScale by rememberSaveable {
        mutableFloatStateOf(
            snapTimetableFontScale(prefs.getFloat(PREF_TIMETABLE_FONT_SCALE, DEFAULT_TIMETABLE_FONT_SCALE)),
        )
    }
    // 空教室「空闲 / 占用」配色主题（三套皮肤通用）
    var roomColorTheme by rememberSaveable {
        mutableStateOf(
            prefs.getString(PREF_ROOM_COLOR_THEME, DEFAULT_ROOM_COLOR_THEME) ?: DEFAULT_ROOM_COLOR_THEME,
        )
    }
    // 每门课的自定义颜色（按课程名，纯展示层，不写数据库、不进备份）
    var courseColorOverrides by remember { mutableStateOf(loadCourseColorOverrides(prefs)) }
    val state = model.state
    val updateController = rememberAppUpdateController()
    CompositionLocalProvider(
        LocalTimetableFontScale provides timetableFontScale,
        LocalCourseColorOverrides provides courseColorOverrides,
        LocalCourseColorEditor provides { courseName, choiceIndex ->
            saveCourseColorOverride(prefs, courseName, choiceIndex)
            courseColorOverrides = loadCourseColorOverrides(prefs)
        },
    ) {
    TimetableTheme(
        mode = mode,
        uiStyle = uiStyle,
        expressiveDynamicColor = expressiveDynamicColor,
        colorPreset = colorPreset,
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize()) {
                if (!state.initialized) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                } else AnimatedContent(targetState = state.signedIn, transitionSpec = {
                    val direction = if (targetState) AnimatedContentTransitionScope.SlideDirection.Left else AnimatedContentTransitionScope.SlideDirection.Right
                    slideIntoContainer(direction, tween(300)) togetherWith slideOutOfContainer(direction, tween(300))
                }, label = "accountNavigation") { signedIn ->
                    if (signedIn) SignedInWorkspace(
                        model = model,
                        mode = mode,
                        uiStyle = uiStyle,
                        navStyle = navStyle,
                        liveBlur = liveBlur,
                        updateController = updateController,
                        changeMode = { value ->
                            mode = value
                            prefs.edit().putString("mode", value).apply()
                        },
                        changeUiStyle = { value ->
                            uiStyle = value
                            prefs.edit().putString("ui_style", value).apply()
                        },
                        changeNavStyle = { value ->
                            navStyle = value
                            prefs.edit().putString("nav_style", value).apply()
                        },
                        changeLiveBlur = { enabled ->
                            liveBlur = enabled
                            prefs.edit().putBoolean("live_blur", enabled).apply()
                        },
                        expressiveDynamicColor = expressiveDynamicColor,
                        changeExpressiveDynamicColor = { enabled ->
                            expressiveDynamicColor = enabled
                            prefs.edit().putBoolean(PREF_EXPRESSIVE_DYNAMIC_COLOR, enabled).apply()
                        },
                        colorPreset = colorPreset,
                        changeColorPreset = { value ->
                            colorPreset = value
                            prefs.edit().putString(PREF_COLOR_PRESET, value).apply()
                        },
                        timetableFontScale = timetableFontScale,
                        changeTimetableFontScale = { value ->
                            val snapped = snapTimetableFontScale(value)
                            timetableFontScale = snapped
                            prefs.edit().putFloat(PREF_TIMETABLE_FONT_SCALE, snapped).apply()
                        },
                        roomColorTheme = roomColorTheme,
                        changeRoomColorTheme = { value ->
                            roomColorTheme = value
                            prefs.edit().putString(PREF_ROOM_COLOR_THEME, value).apply()
                        },
                    ) else LoginPage(model, updateController)
                }
                AppUpdateOverlays(updateController)
            }
        }
    }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SignedInWorkspace(
    model: SchoolViewModel,
    mode: String,
    uiStyle: String,
    navStyle: String,
    liveBlur: Boolean,
    updateController: AppUpdateController,
    changeMode: (String) -> Unit,
    changeUiStyle: (String) -> Unit,
    changeNavStyle: (String) -> Unit,
    changeLiveBlur: (Boolean) -> Unit,
    expressiveDynamicColor: Boolean,
    changeExpressiveDynamicColor: (Boolean) -> Unit,
    colorPreset: String,
    changeColorPreset: (String) -> Unit,
    timetableFontScale: Float,
    changeTimetableFontScale: (Float) -> Unit,
    roomColorTheme: String,
    changeRoomColorTheme: (String) -> Unit,
) {
    val palette = LocalAppPalette.current
    val context = LocalContext.current
    var activeTabName by rememberSaveable { mutableStateOf(AppTab.TIMETABLE.name) }
    val activeTab = remember(activeTabName) { AppTab.entries.firstOrNull { it.name == activeTabName } ?: AppTab.TIMETABLE }
    var secondClassMounted by rememberSaveable { mutableStateOf(false) }
    var secondClassBarCollapsed by rememberSaveable { mutableStateOf(activeTab == AppTab.SECOND_CLASS) }

    var settings by rememberSaveable { mutableStateOf(false) }
    var chooseWeek by remember { mutableStateOf(false) }
    var chooseSemester by remember { mutableStateOf(false) }
    var syncResult by remember { mutableStateOf<Pair<String, String?>?>(null) }
    var editing by remember { mutableStateOf(false) }
    var editCourse by remember { mutableStateOf<SchoolCourse?>(null) }
    var detail by remember { mutableStateOf<SchoolCourse?>(null) }
    var now by remember { mutableStateOf(ZonedDateTime.now(ZoneId.of("Asia/Shanghai"))) }

    val state = model.state
    val semester = state.stored?.download?.semester
    val exportBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(model::exportBackup)
    }
    val restoreBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(model::previewBackup)
    }
    val pager = rememberPagerState(
        initialPage = (state.preview?.week ?: 1) - 1,
        pageCount = { semester?.weekCount ?: 1 },
    )
    val scope = rememberCoroutineScope()

    LaunchedEffect(activeTab) {
        when (activeTab) {
            AppTab.GRADES -> model.loadGrades(force = false)
            AppTab.FREE_ROOMS -> model.loadCampusAndRooms(force = false)
            AppTab.EXAMS -> model.loadExamTasks(force = false)
            AppTab.SECOND_CLASS -> secondClassMounted = true
            AppTab.TIMETABLE -> Unit
        }
    }

    LaunchedEffect(semester?.id) {
        if (semester != null) pager.scrollToPage(((state.preview?.week ?: 1) - 1).coerceIn(0, semester.weekCount - 1))
    }
    LaunchedEffect(pager, semester?.id) {
        snapshotFlow { pager.settledPage }.distinctUntilChanged().collect { model.readWeek(it + 1) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            now = ZonedDateTime.now(ZoneId.of("Asia/Shanghai"))
            delay(30_000)
        }
    }
    LaunchedEffect(state.syncNotice) {
        state.syncNotice?.let { (_, error) ->
            syncResult = (if (error == null) "同步成功" else "同步失败") to error
        }
    }
    LaunchedEffect(state.busy, state.signedIn, state.backupPreview, state.syncReview) {
        if (!state.busy && state.signedIn) model.checkAutomaticSync()
    }

    val goToWeek: (Int) -> Unit = { week ->
        scope.launch { pager.animateScrollToPage(week - 1, animationSpec = tween(380)) }
    }

    val openPortal: () -> Unit = {
        context.startActivity(Intent(context, SchoolPortalActivity::class.java))
    }

    val openAddCourse: () -> Unit = {
        editCourse = null
        editing = true
    }

    val showTimetableFab = activeTab == AppTab.TIMETABLE &&
        !settings &&
        !editing &&
        state.viewingCurrent &&
        semester != null &&
        !palette.isClassic

    Box(Modifier.fillMaxSize()) {
        BackHandler(settings) { settings = false }
        BackHandler(!settings && !editing && activeTab != AppTab.TIMETABLE) {
            activeTabName = AppTab.TIMETABLE.name
        }

        AnimatedContent(
            targetState = editing,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                val direction = if (targetState) AnimatedContentTransitionScope.SlideDirection.Left else AnimatedContentTransitionScope.SlideDirection.Right
                slideIntoContainer(direction, tween(300)) togetherWith slideOutOfContainer(direction, tween(300))
            },
            label = "editorNavigation",
        ) { showingEditor ->
            if (showingEditor && semester != null) {
                CourseEditor(
                    semester = semester,
                    original = editCourse,
                    busy = state.busy,
                    onDismiss = { editing = false },
                    onSave = { courses, delete, done -> model.editCourses(semester, courses, editCourse, delete, done) },
                )
            } else {
                BoxWithConstraints(Modifier.fillMaxSize().background(palette.background)) {
                    val isTabletLayout = maxWidth >= 600.dp
                    // 实验版走自己的导航决策（手机恒为底部胶囊，平板按 nav_style 决定是否用 Rail），
                    // 原两套风格仍走完全相同的 shouldUseFloatingNav。
                    val useFloatingNav = if (uiStyle == UI_STYLE_EXPRESSIVE) {
                        shouldUseExpressiveFloatingNav(
                            navStyle = navStyle,
                            isTabletLayout = isTabletLayout,
                        )
                    } else {
                        shouldUseFloatingNav(
                            navStyle = navStyle,
                            isTabletLayout = isTabletLayout,
                            uiStyle = uiStyle,
                        )
                    }
                    val isSecondClassTab = activeTab == AppTab.SECOND_CLASS
                    val floatingTabs = remember {
                        AppTab.entries.map { tab ->
                            FloatingNavTabItem(
                                id = tab.name,
                                label = tab.label,
                                outlinedIcon = tab.outlinedIcon,
                                filledIcon = tab.filledIcon,
                            )
                        }
                    }
                    // 实验版导航项：仅在 Expressive 风格下构建，原两套风格零分配。
                    val expressiveTabs = remember(uiStyle == UI_STYLE_EXPRESSIVE) {
                        if (uiStyle == UI_STYLE_EXPRESSIVE) {
                            AppTab.entries.map { tab ->
                                ExpressiveNavItem(
                                    id = tab.name,
                                    label = tab.label,
                                    outlinedIcon = tab.outlinedIcon,
                                    filledIcon = tab.filledIcon,
                                )
                            }
                        } else {
                            emptyList()
                        }
                    }

                    val tabsContent: @Composable (Modifier, Dp, Dp, HazeState?, Boolean) -> Unit =
                        { contentModifier, tabBottomClearance, secondBottomClearance, hazeState, enableHazeOnPureTabs ->
                            AnimatedContent(
                                targetState = settings,
                                modifier = contentModifier,
                                transitionSpec = {
                                    val direction = if (targetState) AnimatedContentTransitionScope.SlideDirection.Left else AnimatedContentTransitionScope.SlideDirection.Right
                                    slideIntoContainer(direction, tween(300)) togetherWith slideOutOfContainer(direction, tween(300))
                                },
                                label = "settingsNavigation",
                            ) { showingSettings ->
                                if (showingSettings) {
                                    SettingsPage(
                                        state = state,
                                        semesterLabel = semester?.label,
                                        mode = mode,
                                        uiStyle = uiStyle,
                                        navStyle = navStyle,
                                        liveBlur = liveBlur,
                                        updateController = updateController,
                                        onBack = { settings = false },
                                        onChooseSemester = { chooseSemester = true },
                                        onChangeMode = changeMode,
                                        onChangeUiStyle = changeUiStyle,
                                        onChangeNavStyle = changeNavStyle,
                                        onChangeLiveBlur = changeLiveBlur,
                                        expressiveDynamicColor = expressiveDynamicColor,
                                        onChangeExpressiveDynamicColor = changeExpressiveDynamicColor,
                                        colorPreset = colorPreset,
                                        onChangeColorPreset = changeColorPreset,
                                        timetableFontScale = timetableFontScale,
                                        onChangeTimetableFontScale = changeTimetableFontScale,
                                        roomColorTheme = roomColorTheme,
                                        onChangeRoomColorTheme = changeRoomColorTheme,
                                        onExportBackup = {
                                            exportBackup.launch("安理课表备份-${ZonedDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))}.json")
                                        },
                                        onRestoreBackup = {
                                            restoreBackup.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
                                        },
                                        onOpenPortal = openPortal,
                                        onLogout = { model.logout(); settings = false },
                                    )
                                } else {
                                    Box(Modifier.fillMaxSize()) {
                                        // Keep SecondClassTab (AndroidView WebView) strictly OUTSIDE hazeSource.
                                        if (secondClassMounted) {
                                            val secondActive = activeTab == AppTab.SECOND_CLASS
                                            SecondClassTab(
                                                visible = secondActive,
                                                bottomClearance = secondBottomClearance,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .zIndex(if (secondActive) 2f else 0f)
                                                    .alpha(if (secondActive) 1f else 0f),
                                            )
                                        }

                                        // Pure Compose tabs only: attach hazeSource ONLY when live blur is actively enabled.
                                        if (activeTab != AppTab.SECOND_CLASS) {
                                            val sourceModifier = if (enableHazeOnPureTabs && hazeState != null) {
                                                Modifier.hazeSource(state = hazeState)
                                            } else {
                                                Modifier
                                            }
                                            Box(
                                                Modifier
                                                    .fillMaxSize()
                                                    .then(sourceModifier)
                                                    .zIndex(2f),
                                            ) {
                                                when (activeTab) {
                                                    AppTab.TIMETABLE -> {
                                                        TimetableTabContent(
                                                            model = model,
                                                            pager = pager,
                                                            now = now,
                                                            hasAvailableUpdate = updateController.availableUpdate != null,
                                                            bottomClearance = tabBottomClearance,
                                                            onChooseWeek = { chooseWeek = true },
                                                            onGoToWeek = goToWeek,
                                                            onAddCourse = openAddCourse,
                                                            onOpenSettings = { settings = true },
                                                            onCourseClick = { detail = it },
                                                            onCourseLongClick = {
                                                                if (!state.busy && state.viewingCurrent) {
                                                                    editCourse = it
                                                                    editing = true
                                                                }
                                                            },
                                                            modifier = Modifier.fillMaxSize(),
                                                            uiStyle = uiStyle,
                                                        )
                                                    }
                                                    AppTab.GRADES -> {
                                                        GradesTab(
                                                            report = state.gradeReport,
                                                            loading = state.gradesLoading,
                                                            error = state.gradesError,
                                                            onRefresh = { model.loadGrades(force = true) },
                                                            bottomClearance = tabBottomClearance,
                                                            modifier = Modifier.fillMaxSize(),
                                                            uiStyle = uiStyle,
                                                        )
                                                    }
                                                    AppTab.FREE_ROOMS -> {
                                                        FreeRoomsTab(
                                                            campuses = state.campuses,
                                                            selectedCampusId = state.selectedCampusId,
                                                            selectedBuildingId = state.selectedBuildingId,
                                                            selectedDate = state.freeRoomDate,
                                                            occupancy = state.buildingOccupancy,
                                                            loading = state.freeRoomsLoading,
                                                            error = state.freeRoomsError,
                                                            onSelectCampus = model::selectCampus,
                                                            onSelectBuilding = model::selectBuilding,
                                                            onSelectDate = model::selectFreeRoomDate,
                                                            onRefresh = { model.loadCampusAndRooms(force = true) },
                                                            bottomClearance = tabBottomClearance,
                                                            roomColorTheme = roomColorTheme,
                                                            onSelectRoomColorTheme = changeRoomColorTheme,
                                                            modifier = Modifier.fillMaxSize(),
                                                        )
                                                    }
                                                    AppTab.EXAMS -> {
                                                        ExamsTab(
                                                            tasks = state.examTasks,
                                                            loaded = state.examsLoaded,
                                                            loading = state.examsLoading,
                                                            error = state.examsError,
                                                            semesterLabel = semester?.label.orEmpty(),
                                                            onRefresh = { model.loadExamTasks(force = true) },
                                                            bottomClearance = tabBottomClearance,
                                                            modifier = Modifier.fillMaxSize(),
                                                        )
                                                    }
                                                    AppTab.SECOND_CLASS -> Unit
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                    if (useFloatingNav) {
                        val supportsBlur = remember { supportsLiveBlur() }
                        val activeLiveBlur = liveBlur &&
                            supportsBlur &&
                            !settings &&
                            !isSecondClassTab &&
                            resolveLiquidGlassTier(liveBlurEnabled = liveBlur) != LiquidGlassRenderTier.FROSTED_FALLBACK
                        val hazeState = if (activeLiveBlur) rememberHazeState() else null

                        val showExpandedNav = shouldShowExpandedFloatingNav(
                            inSettings = settings,
                            isSecondClassTab = isSecondClassTab,
                            secondClassBarCollapsed = secondClassBarCollapsed,
                        )
                        val showCollapsedDot = shouldShowCollapsedNavDot(
                            inSettings = settings,
                            isSecondClassTab = isSecondClassTab,
                            secondClassBarCollapsed = secondClassBarCollapsed,
                        )
                        val navBottomInset = WindowInsets.safeDrawing
                            .only(WindowInsetsSides.Bottom)
                            .asPaddingValues()
                            .calculateBottomPadding()
                        // 实验版：FAB 与胶囊同基线并排，因此避让只需给胶囊本身留高；
                        // 原版仍用 floatingNavBottomClearance + timetableBottomClearance（FAB 额外让位）。
                        val baseBottomClearance = if (uiStyle == UI_STYLE_EXPRESSIVE) {
                            expressiveNavBottomClearance(
                                visible = showExpandedNav,
                                navBarInsetBottom = navBottomInset,
                            )
                        } else {
                            floatingNavBottomClearance(
                                visible = showExpandedNav,
                                navBarInsetBottom = navBottomInset,
                            )
                        }
                        val timetableClearance = if (uiStyle == UI_STYLE_EXPRESSIVE) {
                            expressiveTimetableClearance(
                                baseClearance = baseBottomClearance,
                                hasInlineFab = showTimetableFab && showExpandedNav,
                            )
                        } else {
                            timetableBottomClearance(
                                baseClearance = baseBottomClearance,
                                hasBottomOverlayFab = showTimetableFab && showExpandedNav,
                            )
                        }
                        val secondClassClearance = secondClassBottomClearance(
                            expandedNavVisible = showExpandedNav,
                            navBarInsetBottom = navBottomInset,
                        )

                        Box(Modifier.fillMaxSize()) {
                            val contentInsetsModifier = if (!settings) {
                                Modifier
                                    .fillMaxSize()
                                    .windowInsetsPadding(
                                        WindowInsets.safeDrawing.only(
                                            WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                                        ),
                                    )
                            } else {
                                Modifier
                                    .fillMaxSize()
                                    .windowInsetsPadding(WindowInsets.safeDrawing)
                            }

                            tabsContent(
                                contentInsetsModifier,
                                if (activeTab == AppTab.TIMETABLE) timetableClearance else baseBottomClearance,
                                secondClassClearance,
                                hazeState,
                                activeLiveBlur,
                            )

                            // Standalone M3 FAB floating above the right side of the bottom capsule
                            // 实验版此处整体关闭：它的 + 按钮已经并进胶囊同一基线（ExpressiveAddFab），
                            // 不再有“孤立悬在右上方”的那颗 FAB。
                            if (uiStyle != UI_STYLE_EXPRESSIVE) {
                                AnimatedVisibility(
                                    visible = showTimetableFab && showExpandedNav,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .zIndex(3f)
                                        .windowInsetsPadding(
                                            WindowInsets.safeDrawing.only(
                                                WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                                            ),
                                        )
                                        .padding(
                                            end = FLOATING_NAV_HORIZONTAL_MARGIN,
                                            bottom = FLOATING_NAV_BOTTOM_MARGIN +
                                                FLOATING_NAV_BAR_HEIGHT +
                                                FLOATING_TIMETABLE_FAB_GAP,
                                        ),
                                    enter = scaleIn(tween(200), initialScale = 0.78f) + fadeIn(tween(180)),
                                    exit = scaleOut(tween(150), targetScale = 0.78f) + fadeOut(tween(140)),
                                ) {
                                    FloatingActionButton(
                                        onClick = { if (!state.busy) openAddCourse() },
                                        shape = RoundedCornerShape(16.dp),
                                        containerColor = palette.primaryContainer,
                                        contentColor = palette.onPrimaryContainer,
                                        elevation = FloatingActionButtonDefaults.elevation(
                                            defaultElevation = 4.dp,
                                            pressedElevation = 6.dp,
                                        ),
                                        modifier = Modifier.size(FLOATING_TIMETABLE_FAB_SIZE),
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.Add,
                                            contentDescription = "添加课程",
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = showExpandedNav,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .zIndex(3f)
                                    .windowInsetsPadding(
                                        WindowInsets.safeDrawing.only(
                                            WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                                        ),
                                    )
                                    .padding(bottom = FLOATING_NAV_BOTTOM_MARGIN),
                                enter = if (uiStyle == UI_STYLE_EXPRESSIVE) {
                                    slideInVertically(ExpressiveMotion.spatialMedium()) { it } +
                                        fadeIn(ExpressiveMotion.effectFast())
                                } else {
                                    slideInVertically(tween(240)) { it } + fadeIn(tween(200))
                                },
                                exit = if (uiStyle == UI_STYLE_EXPRESSIVE) {
                                    slideOutVertically(ExpressiveMotion.spatialMedium()) { it } +
                                        fadeOut(ExpressiveMotion.effectFast())
                                } else {
                                    slideOutVertically(tween(200)) { it } + fadeOut(tween(160))
                                },
                            ) {
                                if (uiStyle == UI_STYLE_EXPRESSIVE) {
                                    ExpressiveNavDock(
                                        tabs = expressiveTabs,
                                        selectedIndex = activeTab.ordinal,
                                        onSelect = { idx ->
                                            val target = AppTab.entries[idx]
                                            activeTabName = target.name
                                            secondClassBarCollapsed = target == AppTab.SECOND_CLASS
                                        },
                                        onReselect = { idx ->
                                            if (AppTab.entries[idx] == AppTab.SECOND_CLASS) {
                                                secondClassBarCollapsed = true
                                            }
                                        },
                                        showAddFab = showTimetableFab && showExpandedNav,
                                        onAddCourse = { if (!state.busy) openAddCourse() },
                                        hazeState = hazeState,
                                        liveBlurEnabled = activeLiveBlur,
                                        syncing = state.busy,
                                    )
                                } else {
                                    FloatingLiquidGlassNavBar(
                                        tabs = floatingTabs,
                                        selectedIndex = activeTab.ordinal,
                                        onSelect = { idx ->
                                            val target = AppTab.entries[idx]
                                            activeTabName = target.name
                                            secondClassBarCollapsed = target == AppTab.SECOND_CLASS
                                        },
                                        onReselect = { idx ->
                                            if (AppTab.entries[idx] == AppTab.SECOND_CLASS) {
                                                secondClassBarCollapsed = true
                                            }
                                        },
                                        hazeState = hazeState,
                                        liveBlurEnabled = activeLiveBlur,
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = showCollapsedDot,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .zIndex(3f)
                                    .windowInsetsPadding(
                                        WindowInsets.safeDrawing.only(
                                            WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                                        ),
                                    )
                                    .padding(
                                        end = COLLAPSED_NAV_DOT_END_MARGIN,
                                        bottom = COLLAPSED_NAV_DOT_BOTTOM_MARGIN,
                                    ),
                                enter = if (uiStyle == UI_STYLE_EXPRESSIVE) {
                                    scaleIn(ExpressiveMotion.spatialBouncy(), initialScale = 0.72f) +
                                        fadeIn(ExpressiveMotion.effectFast())
                                } else {
                                    scaleIn(tween(200), initialScale = 0.72f) + fadeIn(tween(180))
                                },
                                exit = if (uiStyle == UI_STYLE_EXPRESSIVE) {
                                    scaleOut(ExpressiveMotion.spatialBouncy(), targetScale = 0.72f) +
                                        fadeOut(ExpressiveMotion.effectFast())
                                } else {
                                    scaleOut(tween(150), targetScale = 0.72f) + fadeOut(tween(140))
                                },
                            ) {
                                if (uiStyle == UI_STYLE_EXPRESSIVE) {
                                    ExpressiveCollapsedNavDot(
                                        onClick = { secondClassBarCollapsed = false },
                                    )
                                } else {
                                    CollapsedLiquidGlassNavDot(
                                        onClick = { secondClassBarCollapsed = false },
                                    )
                                }
                            }
                        }
                    } else if (isTabletLayout) {
                        // Tablet & Foldables Unfolded: Left NavigationRail + Main Content (Zero Haze)
                        Row(Modifier.fillMaxSize()) {
                            if (!settings) {
                                if (uiStyle == UI_STYLE_EXPRESSIVE) {
                                    ExpressiveNavigationRail(
                                        tabs = expressiveTabs,
                                        selectedIndex = activeTab.ordinal,
                                        onSelect = { idx ->
                                            activeTabName = AppTab.entries[idx].name
                                            secondClassBarCollapsed = false
                                        },
                                        showAddFab = showTimetableFab,
                                        onAddCourse = { if (!state.busy) openAddCourse() },
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(Color.White)
                                                .border(0.6.dp, palette.outlineVariant, CircleShape)
                                                .padding(3.dp),
                                        ) {
                                            Image(
                                                painter = painterResource(R.drawable.ic_aust_logo),
                                                contentDescription = "安理课表",
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            "安理课表",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.textPrimary,
                                        )
                                    }
                                } else {
                                    NavigationRail(
                                    containerColor = if (palette.isClassic) palette.surface else palette.surfaceContainer,
                                    modifier = Modifier.fillMaxHeight(),
                                    windowInsets = WindowInsets.safeDrawing.only(
                                        WindowInsetsSides.Top + WindowInsetsSides.Bottom + WindowInsetsSides.Start,
                                    ),
                                    header = {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(top = 8.dp, bottom = 10.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White)
                                                    .border(0.6.dp, palette.outlineVariant, CircleShape)
                                                    .padding(3.dp),
                                            ) {
                                                Image(
                                                    painter = painterResource(R.drawable.ic_aust_logo),
                                                    contentDescription = "安理课表",
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                "安理课表",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.textPrimary,
                                            )
                                            AnimatedVisibility(visible = showTimetableFab) {
                                                FloatingActionButton(
                                                    onClick = { if (!state.busy) openAddCourse() },
                                                    shape = RoundedCornerShape(16.dp),
                                                    containerColor = palette.primaryContainer,
                                                    contentColor = palette.onPrimaryContainer,
                                                    elevation = FloatingActionButtonDefaults.elevation(
                                                        defaultElevation = 2.dp,
                                                        pressedElevation = 4.dp,
                                                    ),
                                                    modifier = Modifier
                                                        .padding(top = 12.dp)
                                                        .size(52.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = AppIcons.Add,
                                                        contentDescription = "添加课程",
                                                        modifier = Modifier.size(22.dp),
                                                    )
                                                }
                                            }
                                        }
                                    },
                                ) {
                                    AppTab.entries.forEach { tab ->
                                        val selected = activeTab == tab
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = {
                                                activeTabName = tab.name
                                                secondClassBarCollapsed = false
                                            },
                                            icon = {
                                                Icon(
                                                    if (selected) tab.filledIcon else tab.outlinedIcon,
                                                    contentDescription = tab.label,
                                                    modifier = Modifier.size(22.dp),
                                                )
                                            },
                                            label = { Text(tab.label, fontSize = 11.sp, maxLines = 1) },
                                            colors = NavigationRailItemDefaults.colors(
                                                selectedIconColor = palette.onPrimaryContainer,
                                                selectedTextColor = palette.primary,
                                                indicatorColor = palette.primaryContainer,
                                                unselectedIconColor = palette.textSecondary,
                                                unselectedTextColor = palette.textSecondary,
                                            ),
                                        )
                                    }
                                    }
                                    VerticalDivider(thickness = 0.6.dp, color = palette.outlineVariant.copy(alpha = 0.55f))
                                }
                            }
                            tabsContent(
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .windowInsetsPadding(
                                        WindowInsets.safeDrawing.only(
                                            WindowInsetsSides.Top + WindowInsetsSides.Bottom + WindowInsetsSides.End +
                                                if (settings) WindowInsetsSides.Start else WindowInsetsSides.End,
                                        ),
                                    ),
                                0.dp,
                                0.dp,
                                null,
                                false,
                            )
                        }
                    } else {
                        // Classic Phone Portrait: Solid Bottom 5-Tab NavigationBar (Zero Haze)
                        val classicTimetableClearance = timetableBottomClearance(
                            baseClearance = 0.dp,
                            hasBottomOverlayFab = showTimetableFab,
                        )
                        Scaffold(
                            containerColor = palette.background,
                            floatingActionButton = {
                                AnimatedVisibility(
                                    visible = showTimetableFab,
                                    enter = scaleIn(tween(200), initialScale = 0.78f) + fadeIn(tween(180)),
                                    exit = scaleOut(tween(150), targetScale = 0.78f) + fadeOut(tween(140)),
                                ) {
                                    FloatingActionButton(
                                        onClick = { if (!state.busy) openAddCourse() },
                                        shape = RoundedCornerShape(16.dp),
                                        containerColor = palette.primaryContainer,
                                        contentColor = palette.onPrimaryContainer,
                                        modifier = Modifier.size(FLOATING_TIMETABLE_FAB_SIZE),
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.Add,
                                            contentDescription = "添加课程",
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }
                            },
                            bottomBar = {
                                if (!settings) {
                                    Column {
                                        HorizontalDivider(thickness = 0.5.dp, color = palette.outlineVariant.copy(alpha = 0.6f))
                                        NavigationBar(
                                            containerColor = if (palette.isClassic) palette.surface else palette.surfaceContainer,
                                            tonalElevation = 0.dp,
                                        ) {
                                            AppTab.entries.forEach { tab ->
                                                val selected = activeTab == tab
                                                NavigationBarItem(
                                                    selected = selected,
                                                    onClick = {
                                                        activeTabName = tab.name
                                                        secondClassBarCollapsed = false
                                                    },
                                                    icon = {
                                                        Icon(
                                                            if (selected) tab.filledIcon else tab.outlinedIcon,
                                                            contentDescription = tab.label,
                                                            modifier = Modifier.size(21.dp),
                                                        )
                                                    },
                                                    label = { Text(tab.label, fontSize = 11.sp, maxLines = 1) },
                                                    colors = NavigationBarItemDefaults.colors(
                                                        selectedIconColor = palette.onPrimaryContainer,
                                                        selectedTextColor = palette.primary,
                                                        indicatorColor = palette.primaryContainer,
                                                        unselectedIconColor = palette.textSecondary,
                                                        unselectedTextColor = palette.textSecondary,
                                                    ),
                                                )
                                            }
                                        }
                                    }
                                }
                            },
                        ) { padding ->
                            tabsContent(
                                Modifier.fillMaxSize().padding(padding),
                                if (activeTab == AppTab.TIMETABLE) classicTimetableClearance else 0.dp,
                                0.dp,
                                null,
                                false,
                            )
                        }
                    }
                }
            }
        }

        // M3 ModalBottomSheet: 切换学期
        if (chooseSemester) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { chooseSemester = false },
                sheetState = sheetState,
                sheetMaxWidth = 520.dp,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                containerColor = palette.surfaceContainerLow,
                dragHandle = { BottomSheetDefaults.DragHandle(color = palette.outlineVariant) },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "切换学期",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        M3TonalPillButton(
                            label = if (state.busy) "获取中…" else "获取学校学期",
                            leadingIcon = AppIcons.Refresh,
                            enabled = !state.busy,
                            onClick = model::loadSemesters,
                        )
                    }
                    if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = palette.primary)
                    state.semesters.forEach { choice ->
                        val selected = choice.semester == semester
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) palette.primaryContainer else palette.surface,
                            onClick = {
                                if (!state.busy) {
                                    model.selectSemester(choice)
                                    chooseSemester = false
                                    settings = false
                                }
                            },
                            enabled = !state.busy,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        choice.semester.label,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) palette.onPrimaryContainer else palette.textPrimary,
                                    )
                                    Text(
                                        listOfNotNull(
                                            if (choice.key == state.currentKey) "当前学期" else null,
                                            if (choice.saved) "已保存至本地" else "首次查看需联网",
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) palette.onPrimaryContainer.copy(alpha = 0.8f) else palette.textSecondary,
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = AppIcons.Check,
                                        contentDescription = "已选中",
                                        tint = palette.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = state.syncReview != null,
            enter = slideInHorizontally(tween(300)) { it },
            exit = slideOutHorizontally(tween(300)) { it },
        ) {
            val displayedReview = remember { state.syncReview }
            displayedReview?.let { review ->
                SyncReviewPage(review, state.busy, model::cancelSyncReview, model::confirmSyncReview)
            }
        }

        state.notice?.let { message ->
            AlertDialog(
                onDismissRequest = model::dismissNotice,
                shape = RoundedCornerShape(28.dp),
                containerColor = palette.surfaceContainerHigh,
                icon = {
                    Icon(
                        imageVector = AppIcons.Info,
                        contentDescription = null,
                        tint = palette.primary,
                    )
                },
                title = { Text("提示", fontWeight = FontWeight.SemiBold) },
                text = { Text(message, color = palette.textSecondary) },
                confirmButton = {
                    Button(
                        onClick = model::dismissNotice,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary,
                        ),
                    ) { Text("确认") }
                },
            )
        }

        state.backupPreview?.let { backup ->
            AlertDialog(
                onDismissRequest = model::cancelRestore,
                shape = RoundedCornerShape(28.dp),
                containerColor = palette.surfaceContainerHigh,
                title = { Text("恢复这份备份？", fontWeight = FontWeight.SemiBold) },
                text = {
                    Column(
                        Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            "备份时间：${
                                Instant.ofEpochMilli(backup.createdAt)
                                    .atZone(ZoneId.of("Asia/Shanghai"))
                                    .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                            }",
                            style = TabularNumberStyle.copy(color = palette.textPrimary),
                        )
                        Text(
                            "${backup.semesters.size} 个学期 · ${backup.courses} 次上课",
                            style = TabularNumberStyle.copy(color = palette.primary, fontWeight = FontWeight.Medium),
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                backup.semesters.joinToString("\n"),
                                fontSize = 12.5.sp,
                                color = palette.textSecondary,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                        Text(
                            "将覆盖全部学期的课表和备注，备份后的修改将丢失。",
                            fontSize = 12.5.sp,
                            color = palette.danger,
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = model::restoreBackup,
                        enabled = !state.busy,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary,
                        ),
                    ) { Text("确认恢复") }
                },
                dismissButton = {
                    TextButton(onClick = model::cancelRestore, enabled = !state.busy) {
                        Text("取消", color = palette.textSecondary)
                    }
                },
            )
        }

        // M3 ModalBottomSheet: 选择周次
        if (chooseWeek && semester != null) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val currentTeachingWeek = semester.weekAt(now.toLocalDate())
            val selectedWeek = pager.currentPage + 1
            ModalBottomSheet(
                onDismissRequest = { chooseWeek = false },
                sheetState = sheetState,
                sheetMaxWidth = 520.dp,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                containerColor = palette.surfaceContainerLow,
                dragHandle = { BottomSheetDefaults.DragHandle(color = palette.outlineVariant) },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "选择周次",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                            )
                            Text(
                                currentTeachingWeek?.let { "当前教学周：第 $it 周" } ?: semester.label,
                                fontSize = 12.sp,
                                style = TabularNumberStyle,
                                color = palette.textSecondary,
                            )
                        }
                        if (currentTeachingWeek != null && currentTeachingWeek != selectedWeek) {
                            M3TonalPillButton(
                                label = "回到本周",
                                onClick = {
                                    goToWeek(currentTeachingWeek)
                                    chooseWeek = false
                                },
                            )
                        }
                    }
                    (1..semester.weekCount).chunked(5).forEach { weeks ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            weeks.forEach { week ->
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    WeekNumberButton(
                                        week = week,
                                        selected = week == selectedWeek,
                                        isCurrentWeek = week == currentTeachingWeek,
                                    ) {
                                        goToWeek(week)
                                        chooseWeek = false
                                    }
                                }
                            }
                            repeat(5 - weeks.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }

        syncResult?.let { (title, reason) ->
            AlertDialog(
                onDismissRequest = { syncResult = null; model.dismissSyncNotice() },
                shape = RoundedCornerShape(28.dp),
                containerColor = palette.surfaceContainerHigh,
                title = {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                    )
                },
                text = reason?.let {
                    {
                        Text(
                            it,
                            modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                            color = palette.textSecondary,
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { syncResult = null; model.dismissSyncNotice() },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary,
                        ),
                    ) { Text("确认") }
                },
            )
        }

        // M3 ModalBottomSheet: 课程详情
        detail?.let { course ->
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val courseToken = courseColorFor(
                course.name,
                palette.isDark,
                uiStyle = if (palette.isClassic) UI_STYLE_CLASSIC else UI_STYLE_M3,
                overrideIndex = LocalCourseColorOverrides.current[course.name],
            )
            val sourceLabel = when {
                course.manual -> "手动添加"
                course.localId != null -> "学校教务 · 已单独修改"
                else -> "学校教务"
            }
            val weekNum = semester?.weekAt(course.date)
            ModalBottomSheet(
                onDismissRequest = { detail = null },
                sheetState = sheetState,
                sheetMaxWidth = 520.dp,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                containerColor = palette.surfaceContainerLow,
                dragHandle = { BottomSheetDefaults.DragHandle(color = palette.outlineVariant) },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(horizontal = 22.dp)
                        .padding(bottom = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = courseToken.bg,
                        ) {
                            Text(
                                text = sourceLabel,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = courseToken.title,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        if (weekNum != null) {
                            Surface(
                                shape = CircleShape,
                                color = palette.secondaryContainer,
                            ) {
                                Text(
                                    text = "第 $weekNum 周",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    style = TabularNumberStyle,
                                    color = palette.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    Text(
                        text = course.name,
                        fontSize = 22.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                    )

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = palette.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CourseDetailInfoRow(
                                icon = AppIcons.Schedule,
                                label = "时间",
                                value = "${course.date} 周${"一二三四五六日"[course.date.dayOfWeek.value - 1]} · ${course.start}—${course.end}",
                            )
                            CourseDetailInfoRow(
                                icon = AppIcons.LocationOn,
                                label = "地点",
                                value = course.rooms.joinToString("、").ifBlank { "待定" },
                            )
                            CourseDetailInfoRow(
                                icon = AppIcons.Person,
                                label = "教师",
                                value = course.teachers.joinToString("、").ifBlank { "未填写" },
                            )
                            CourseDetailInfoRow(
                                icon = AppIcons.Notes,
                                label = "备注",
                                value = course.notes.ifBlank { "暂无" },
                            )
                        }
                    }

                    val detailColorEditor = LocalCourseColorEditor.current
                    val detailColorOverrides = LocalCourseColorOverrides.current
                    CourseColorPickerRow(
                        courseName = course.name,
                        currentIndex = detailColorOverrides[course.name],
                        onPick = { index -> detailColorEditor(course.name, index) },
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = { detail = null },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f).height(44.dp),
                        ) {
                            Text("关闭")
                        }
                        if (state.viewingCurrent && !state.busy) {
                            Button(
                                onClick = {
                                    val target = course
                                    detail = null
                                    editCourse = target
                                    editing = true
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primary,
                                    contentColor = palette.onPrimary,
                                ),
                                modifier = Modifier.weight(1f).height(44.dp),
                            ) {
                                Icon(
                                    imageVector = AppIcons.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("编辑 / 调课", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseDetailInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
) {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = palette.primary,
            modifier = Modifier.padding(top = 2.dp).size(18.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 11.sp, color = palette.textMuted)
            Text(
                text = value,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                style = TabularNumberStyle,
                color = palette.textPrimary,
            )
        }
    }
}

@Composable
private fun TimetableTabContent(
    model: SchoolViewModel,
    pager: androidx.compose.foundation.pager.PagerState,
    now: ZonedDateTime,
    hasAvailableUpdate: Boolean,
    bottomClearance: Dp,
    onChooseWeek: () -> Unit,
    onGoToWeek: (Int) -> Unit,
    onAddCourse: () -> Unit,
    onOpenSettings: () -> Unit,
    onCourseClick: (SchoolCourse) -> Unit,
    onCourseLongClick: (SchoolCourse) -> Unit,
    modifier: Modifier = Modifier,
    uiStyle: String = UI_STYLE_M3,
) {
    val palette = LocalAppPalette.current
    val state = model.state
    val semester = state.stored?.download?.semester
    val preview = state.stored?.week((pager.settledPage + 1).coerceAtMost(semester?.weekCount ?: 1))
    val hasBusinessSwitcher = state.signedIn && state.viewingCurrent && state.businesses.size > 1

    // ---- 实验分支：Material 3 Expressive（流光实验版）----
    // 整段在独立文件中实现，这里只做“分流 + 把私有 WeekTimeline 作为插槽注入”，
    // 原 m3 / classic 的渲染路径一个字符都没有改动。
    if (uiStyle == UI_STYLE_EXPRESSIVE) {
        ExpressiveTimetablePage(
            model = model,
            pager = pager,
            now = now,
            hasAvailableUpdate = hasAvailableUpdate,
            bottomClearance = bottomClearance,
            onChooseWeek = onChooseWeek,
            onGoToWeek = onGoToWeek,
            onOpenSettings = onOpenSettings,
            gridSlot = { weekPreview, clearance ->
                WeekTimeline(
                    preview = weekPreview,
                    now = now,
                    bottomClearance = clearance,
                    onCourse = onCourseClick,
                    onEdit = onCourseLongClick,
                    modifier = Modifier.fillMaxSize(),
                    expressiveScroll = clearance > 0.dp,
                    expressiveStyle = true,
                )
            },
            modifier = modifier,
        )
        return
    }

    Column(modifier.background(palette.background)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surface)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Two-line academic header with clean week selector pill
                Surface(
                    onClick = onChooseWeek,
                    enabled = preview != null,
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Transparent,
                ) {
                    Column(Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = preview?.let { "第 ${it.week} 周" } ?: "安理课表",
                                fontSize = if (palette.isClassic) 18.sp else 22.sp,
                                fontWeight = if (palette.isClassic) FontWeight.Bold else FontWeight.SemiBold,
                                style = TabularNumberStyle,
                                color = palette.textPrimary,
                                maxLines = 1,
                            )
                            if (preview != null) {
                                Icon(
                                    imageVector = AppIcons.ArrowDropDown,
                                    contentDescription = "切换周次",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!state.viewingCurrent && semester != null) {
                                Text(
                                    text = semester.label,
                                    fontSize = 11.5.sp,
                                    color = palette.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            preview?.let {
                                val range = it.semester.range(it.week)
                                Text(
                                    text = "${range.start.format(DateTimeFormatter.ofPattern("M.d"))}—${range.end.format(DateTimeFormatter.ofPattern("M.d"))}",
                                    fontSize = 12.sp,
                                    style = TabularNumberStyle,
                                    color = palette.textSecondary,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.weight(1f))

                if (state.viewingCurrent) {
                    M3TonalPillButton(
                        label = "本周",
                        enabled = semester?.weekAt(now.toLocalDate()) != null,
                        onClick = { semester?.weekAt(now.toLocalDate())?.let(onGoToWeek) },
                    )
                }
                if (state.viewingCurrent && palette.isClassic) {
                    M3HeaderIconButton(
                        icon = AppIcons.Add,
                        contentDescription = "添加课程",
                        enabled = semester != null && !state.busy,
                        onClick = onAddCourse,
                    )
                }
                if (state.viewingCurrent) {
                    M3HeaderIconButton(
                        icon = AppIcons.Sync,
                        contentDescription = "同步课表",
                        enabled = !state.busy && !state.storageProblem,
                        onClick = { model.readCurrent() },
                    )
                }
                M3HeaderIconButton(
                    icon = AppIcons.Settings,
                    contentDescription = "设置",
                    showBadge = hasAvailableUpdate,
                    onClick = onOpenSettings,
                )
            }
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = palette.outlineVariant.copy(alpha = if (palette.isClassic) 1f else 0.45f),
        )

        if (state.busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth(), color = palette.primary)
            Text(
                if (state.status == "登录中…") "登录中…" else state.status,
                Modifier.padding(horizontal = 14.dp, vertical = 3.dp),
                fontSize = 11.sp,
                color = palette.textSecondary,
            )
        }

        if (preview == null) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(start = 24.dp, top = 24.dp, end = 24.dp, bottom = 24.dp + bottomClearance),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(state.status, color = palette.textSecondary)
                    if (state.signedIn && !state.busy) {
                        Button(
                            onClick = { model.readCurrent() },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary,
                            ),
                        ) { Text("同步整学期课表") }
                    }
                }
            }
        } else {
            HorizontalPager(state = pager, modifier = Modifier.weight(1f), beyondViewportPageCount = 1) { page ->
                state.stored?.week(page + 1)?.let { weekPreview ->
                    WeekTimeline(
                        preview = weekPreview,
                        now = now,
                        bottomClearance = if (hasBusinessSwitcher) 0.dp else bottomClearance,
                        onCourse = onCourseClick,
                        onEdit = onCourseLongClick,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        if (hasBusinessSwitcher) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, top = 4.dp, end = 12.dp, bottom = 4.dp + bottomClearance),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.businesses.forEach { business ->
                    FilledTonalButton(onClick = { model.readCurrent(business) }, enabled = !state.busy) {
                        Text(business.name)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsPage(
    state: cn.aust.mytimetable.school.SchoolUiState,
    semesterLabel: String?,
    mode: String,
    uiStyle: String,
    navStyle: String,
    liveBlur: Boolean,
    updateController: AppUpdateController,
    onBack: () -> Unit,
    onChooseSemester: () -> Unit,
    onChangeMode: (String) -> Unit,
    onChangeUiStyle: (String) -> Unit,
    onChangeNavStyle: (String) -> Unit,
    onChangeLiveBlur: (Boolean) -> Unit,
    expressiveDynamicColor: Boolean,
    onChangeExpressiveDynamicColor: (Boolean) -> Unit,
    colorPreset: String,
    onChangeColorPreset: (String) -> Unit,
    timetableFontScale: Float,
    onChangeTimetableFontScale: (Float) -> Unit,
    roomColorTheme: String,
    onChangeRoomColorTheme: (String) -> Unit,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onOpenPortal: () -> Unit,
    onLogout: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val remoteUpdate = updateController.availableUpdate
    val blurSupported = remember { supportsLiveBlur() }
    var showRollbackDialog by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(if (palette.isClassic) 14.dp else 22.dp)
    val cardBorder = if (palette.isClassic) BorderStroke(0.6.dp, palette.outlineVariant) else null

    Box(
        Modifier.fillMaxSize().background(palette.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // M3 Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                M3HeaderIconButton(
                    icon = AppIcons.ArrowBack,
                    contentDescription = "返回课表",
                    onClick = onBack,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    "设置",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                )
            }

            // Group 1: 外观与风格
            SettingsSectionCard(title = "外观与风格", shape = cardShape, border = cardBorder) {
                Text(
                    "界面风格",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
                listOf(
                    Triple(UI_STYLE_EXPRESSIVE, "Material 3 Expressive（推荐）", "Google AI 时代多色流光、实时磨砂胶囊、异形几何与弹簧动效"),
                    Triple(UI_STYLE_M3, "Material 3 现代", "Tonal 色阶层级、无边框课表块、悬浮胶囊底栏与独立添加钮"),
                    Triple(UI_STYLE_CLASSIC, "经典原版", "冷灰蓝配色、1dp 课表细边框、贴边底栏与顶栏快速入口"),
                ).let { options ->
                    if (uiStyle == UI_STYLE_EXPRESSIVE) {
                        // Pixel 风格分段卡片：外侧大圆角 + 内侧小圆角，按压时圆角弹性鼓起。
                        ExpressiveSegmentedGroup {
                            options.forEachIndexed { index, (value, label, desc) ->
                                ExpressiveChoiceItem(
                                    index = index,
                                    count = options.size,
                                    selected = uiStyle == value,
                                    title = label,
                                    subtitle = desc,
                                    onClick = { onChangeUiStyle(value) },
                                )
                            }
                        }
                    } else {
                        options.forEach { (value, label, desc) ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 56.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .selectable(selected = uiStyle == value, role = Role.RadioButton, onClick = { onChangeUiStyle(value) })
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = uiStyle == value, onClick = null)
                                Column(Modifier.padding(start = 12.dp)) {
                                    Text(label, fontSize = 14.5.sp, color = palette.textPrimary)
                                    Text(desc, fontSize = 11.5.sp, lineHeight = 16.sp, color = palette.textSecondary)
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = palette.gridLine,
                    modifier = Modifier.padding(vertical = 8.dp),
                )

                Text(
                    "深浅主题",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
                listOf("light" to "浅色模式", "dark" to "深色模式", "system" to "跟随系统").forEach { (value, label) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .selectable(selected = mode == value, role = Role.RadioButton, onClick = { onChangeMode(value) })
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = mode == value, onClick = null)
                        Text(label, fontSize = 14.5.sp, color = palette.textPrimary, modifier = Modifier.padding(start = 12.dp))
                    }
                }

                if (uiStyle == UI_STYLE_EXPRESSIVE) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = palette.gridLine,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                    Text(
                        "配色方案",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                    Text(
                        "除了「跟随壁纸」外，另外内置了 8 套高饱和度色板：均由同一套 M3 色调阶梯生成，深浅模式自动适配。",
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp).padding(bottom = 6.dp),
                    )
                    ExpressiveSegmentedGroup {
                        ColorPresets.forEachIndexed { index, preset ->
                            ExpressivePresetItem(
                                index = index,
                                count = ColorPresets.size,
                                selected = colorPreset == preset.id,
                                preset = preset,
                                enabled = !preset.isDynamic || supportsDynamicColor(),
                                onClick = { onChangeColorPreset(preset.id) },
                            )
                        }
                    }
                }

                if (uiStyle != UI_STYLE_CLASSIC && navStyle != NAV_STYLE_CLASSIC) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = palette.gridLine,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                    val blurDesc = when {
                        isVirtualizedAndroidContainer ->
                            "已检测到兼容容器环境（如卓易通），自动禁用实时模糊与着色器以防闪退与白屏"
                        !blurSupported ->
                            "当前系统版本不支持硬件实时模糊（需 Android 12+），已使用高对比度实色胶囊"
                        else ->
                            "默认开启以呈现悬浮底栏实时磨砂与 Gemini 多色流光；关闭后切换为纯实色胶囊"
                    }
                    if (uiStyle == UI_STYLE_EXPRESSIVE) {
                        ExpressiveSwitchItem(
                            index = 0,
                            count = 1,
                            title = "实时磨砂与流光效果",
                            subtitle = blurDesc,
                            checked = liveBlur && blurSupported,
                            enabled = blurSupported,
                            onCheckedChange = onChangeLiveBlur,
                        )
                    } else {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    "实时背景模糊与光效",
                                    fontSize = 14.5.sp,
                                    color = if (blurSupported) palette.textPrimary else palette.textMuted,
                                )
                                Text(
                                    blurDesc,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    color = palette.textSecondary,
                                )
                            }
                            Switch(
                                checked = liveBlur && blurSupported,
                                enabled = blurSupported,
                                onCheckedChange = onChangeLiveBlur,
                            )
                        }
                    }
                }

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = palette.gridLine,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
                Text(
                    "课表字号",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
                Text(
                    "只影响课表格子里的课名、教室与时间轴刻度，不放大顶栏与底栏；字太小或晚课块挤时可切「大 / 特大」。",
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp).padding(bottom = 8.dp),
                )
                TimetableFontScaleSelector(
                    value = timetableFontScale,
                    onChange = onChangeTimetableFontScale,
                )
            }

            // Group 2: 导航栏布局
            SettingsSectionCard(title = "导航栏布局", shape = cardShape, border = cardBorder) {
                listOf(
                    Triple(
                        NAV_STYLE_AUTO,
                        "智能适配（默认）",
                        if (uiStyle == UI_STYLE_CLASSIC) {
                            "经典风格下自动采用贴边底栏/平板左侧栏"
                        } else {
                            "手机采用底部悬浮胶囊，平板采用左侧 NavigationRail"
                        },
                    ),
                    Triple(NAV_STYLE_FLOATING, "悬浮胶囊底栏", "手机与平板统一采用底部居中悬浮胶囊"),
                    Triple(NAV_STYLE_CLASSIC, "经典贴边布局", "统一采用平板左侧栏与手机贴边底栏，兼容更稳"),
                ).let { options ->
                    if (uiStyle == UI_STYLE_EXPRESSIVE) {
                        ExpressiveSegmentedGroup {
                            options.forEachIndexed { index, (value, label, desc) ->
                                ExpressiveChoiceItem(
                                    index = index,
                                    count = options.size,
                                    selected = navStyle == value,
                                    title = label,
                                    subtitle = desc,
                                    onClick = { onChangeNavStyle(value) },
                                )
                            }
                        }
                    } else {
                        options.forEach { (value, label, desc) ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 56.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .selectable(selected = navStyle == value, role = Role.RadioButton, onClick = { onChangeNavStyle(value) })
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = navStyle == value, onClick = null)
                                Column(Modifier.padding(start = 12.dp)) {
                                    Text(label, fontSize = 14.5.sp, color = palette.textPrimary)
                                    Text(desc, fontSize = 11.5.sp, lineHeight = 16.sp, color = palette.textSecondary)
                                }
                            }
                        }
                    }
                }
            }

            // Group 3: 学期与数据备份
            SettingsSectionCard(title = "学期与数据互通", shape = cardShape, border = cardBorder) {
                if (uiStyle == UI_STYLE_EXPRESSIVE) {
                    // Pixel 风格分段卡片：学期选择 + 备份互通操作
                    ExpressiveSegmentedGroup {
                        ExpressiveActionItem(
                            index = 0,
                            count = 3,
                            title = "当前学期",
                            subtitle = semesterLabel ?: "点击选择或拉取学校学期",
                            enabled = !state.busy,
                            onClick = onChooseSemester,
                            trailing = {
                                Icon(
                                    imageVector = AppIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = palette.textMuted,
                                    modifier = Modifier.size(20.dp),
                                )
                            },
                        )
                        ExpressiveActionItem(
                            index = 1,
                            count = 3,
                            title = "导出备份",
                            subtitle = "导出 shike-timetable v1 JSON，兼容纯血鸿蒙版",
                            enabled = !state.busy && state.stored != null && !state.storageProblem,
                            onClick = onExportBackup,
                        )
                        ExpressiveActionItem(
                            index = 2,
                            count = 3,
                            title = "恢复备份",
                            subtitle = "从 JSON 恢复课表与本地调课，覆盖前会二次确认",
                            enabled = !state.busy,
                            onClick = onRestoreBackup,
                        )
                    }
                } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !state.busy, onClick = onChooseSemester)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("当前学期", fontSize = 14.5.sp, color = palette.textPrimary)
                        Text(
                            semesterLabel ?: "点击选择或拉取学校学期",
                            fontSize = 12.sp,
                            style = TabularNumberStyle,
                            color = palette.primary,
                        )
                    }
                    Icon(
                        imageVector = AppIcons.ChevronRight,
                        contentDescription = null,
                        tint = palette.textMuted,
                        modifier = Modifier.size(20.dp),
                    )
                }

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = palette.gridLine,
                    modifier = Modifier.padding(vertical = 8.dp),
                )

                Text(
                    "备份与互通（兼容纯血鸿蒙版 JSON）",
                    fontSize = 12.sp,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilledTonalButton(
                        onClick = onExportBackup,
                        enabled = !state.busy && state.stored != null && !state.storageProblem,
                        shape = CircleShape,
                        modifier = Modifier.weight(1f),
                    ) { Text("导出备份") }
                    FilledTonalButton(
                        onClick = onRestoreBackup,
                        enabled = !state.busy,
                        shape = CircleShape,
                        modifier = Modifier.weight(1f),
                    ) { Text("恢复备份") }
                }
                }
            }

            // Group 4: 版本与账号
            SettingsSectionCard(title = "版本与账号", shape = cardShape, border = cardBorder) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("版本与更新", fontSize = 14.5.sp, color = palette.textPrimary)
                        Text(
                            "自动从国内加速节点与 GitHub 检测新版，覆盖安装保留全部课表数据。",
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    if (remoteUpdate != null) {
                        Surface(shape = CircleShape, color = palette.urgentBg) {
                            Text(
                                "新版 v${remoteUpdate.displayVersionName}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                style = TabularNumberStyle,
                                color = palette.urgentText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = if (updateController.isLocalPrerelease) palette.primaryContainer else palette.surfaceContainerLow,
                        ) {
                            Text(
                                "v${updateController.localDisplayVersionName}",
                                fontSize = 11.5.sp,
                                fontWeight = if (updateController.isLocalPrerelease) FontWeight.SemiBold else FontWeight.Normal,
                                style = TabularNumberStyle,
                                color = if (updateController.isLocalPrerelease) palette.onPrimaryContainer else palette.textSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilledTonalButton(
                        onClick = { updateController.triggerCheck(manual = true) },
                        enabled = !updateController.checking,
                        shape = CircleShape,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            when {
                                updateController.checking -> "正在检查…"
                                remoteUpdate != null -> "查看新版 v${remoteUpdate.displayVersionName}"
                                else -> "检查更新"
                            },
                            maxLines = 1,
                        )
                    }
                    FilledTonalButton(
                        onClick = { updateController.openUrl(AppUpdateChecker.GITHUB_RELEASES_LATEST_PAGE) },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f),
                    ) { Text("GitHub 发布页", maxLines = 1) }
                }

                if (updateController.isLocalPrerelease) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showRollbackDialog = true },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("回退至 v${AppUpdateChecker.STABLE_ROLLBACK_VERSION} 稳定版（含无损备份指引）")
                    }
                }

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = palette.gridLine,
                    modifier = Modifier.padding(vertical = 12.dp),
                )

                OutlinedButton(
                    onClick = onOpenPortal,
                    enabled = !state.busy,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("打开教务网页版核对") }

                if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp), color = palette.primary)

                Spacer(Modifier.height(8.dp))

                OutlinedButton(
                    onClick = onLogout,
                    enabled = state.signedIn || state.vaultProblem,
                    shape = CircleShape,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.danger),
                    border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("退出当前账号") }
            }

            Spacer(Modifier.height(16.dp))
        }

        if (showRollbackDialog) {
            val stableVersion = AppUpdateChecker.STABLE_ROLLBACK_VERSION
            AlertDialog(
                onDismissRequest = { showRollbackDialog = false },
                shape = RoundedCornerShape(if (palette.isClassic) 22.dp else 28.dp),
                containerColor = palette.surfaceContainerHigh,
                icon = { Icon(AppIcons.Info, contentDescription = null, tint = palette.primary) },
                title = {
                    Text(
                        "回退至 v$stableVersion 稳定版",
                        fontWeight = FontWeight.SemiBold,
                        style = TabularNumberStyle,
                    )
                },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            "你当前正在使用测试版（v${updateController.localDisplayVersionName}），提供两种回退方式：",
                            fontSize = 13.sp,
                            color = palette.textPrimary,
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("方式一：免卸载还原旧版外观", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = palette.primary)
                                Text(
                                    "直接在本页顶部「界面风格」选择「经典原版」，即可保留数据并立即恢复旧版配色、细边框课表与贴边底栏。",
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    color = palette.textSecondary,
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("方式二：彻底降级至 v$stableVersion 安装包", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = palette.primary)
                                Text(
                                    "受 Android 系统限制，高版本号无法直接覆盖降级安装。请按以下 3 步无损回退：\n" +
                                        "1. 先点击下方「导出课表备份」保存本地 JSON；\n" +
                                        "2. 下载 v$stableVersion 稳定版安装包，卸载当前测试版后再安装；\n" +
                                        "3. 登录旧版并在设置中「恢复备份」，即可完整找回全部课表与个人调课。",
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    color = palette.textSecondary,
                                )
                            }
                        }
                        FilledTonalButton(
                            onClick = {
                                showRollbackDialog = false
                                onExportBackup()
                            },
                            enabled = !state.busy && state.stored != null && !state.storageProblem,
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("1. 先导出课表备份（推荐）") }
                        Button(
                            onClick = {
                                showRollbackDialog = false
                                updateController.openUrl(AppUpdateChecker.STABLE_ROLLBACK_MIRROR_APK_URL)
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("2. 下载 v$stableVersion 稳定版（国内加速）") }
                        OutlinedButton(
                            onClick = {
                                showRollbackDialog = false
                                updateController.openUrl(AppUpdateChecker.STABLE_ROLLBACK_RELEASE_PAGE)
                            },
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("备用：前往 v$stableVersion GitHub 页面") }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showRollbackDialog = false }) { Text("关闭") }
                },
            )
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    shape: RoundedCornerShape,
    border: BorderStroke?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalAppPalette.current
    Surface(
        shape = shape,
        color = palette.surface,
        border = border,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.primary,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            )
            content()
        }
    }
}

@Composable
private fun LoginPage(model: SchoolViewModel, updateController: AppUpdateController) {
    val palette = LocalAppPalette.current
    val context = LocalContext.current
    // Credentials deliberately do not survive saved-instance-state serialization.
    var account by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val state = model.state
    val focus = LocalFocusManager.current
    val ready = !state.busy && !state.vaultProblem && !state.storageProblem && account.isNotBlank() && password.isNotEmpty()
    val submit = {
        if (ready) {
            focus.clearFocus()
            model.login(account, password)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(palette.background)
            .safeDrawingPadding()
            .imePadding(),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(if (palette.isClassic) 24.dp else 28.dp),
            color = palette.surface,
            shadowElevation = if (palette.isClassic) 0.dp else 2.dp,
            border = if (palette.isClassic) BorderStroke(0.8.dp, palette.outlineVariant) else null,
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 20.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 26.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(palette.primaryContainer.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(0.8.dp, palette.outlineVariant.copy(alpha = 0.5f), CircleShape)
                            .padding(4.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_aust_logo),
                            contentDescription = "安理课表",
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Text("安理课表", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                Text(
                    "第三方开源课表工具（非官方）· 手机与平板双端自适应",
                    fontSize = 12.sp,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(2.dp))
                OutlinedTextField(
                    value = account,
                    onValueChange = { account = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("学号") },
                    placeholder = { Text("请输入本人学号") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    enabled = !state.busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("教务密码") },
                    placeholder = { Text("默认一般为身份证后六位") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    enabled = !state.busy,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                )
                Text(
                    "提示：账号为本人学号，教务初始密码默认一般为身份证后六位（若已修改请填写新密码）。",
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = palette.textMuted,
                    modifier = Modifier.fillMaxWidth(),
                )
                state.error?.let { Text(it, color = palette.danger, style = MaterialTheme.typography.bodySmall) }
                Button(
                    onClick = submit,
                    enabled = ready,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = if (palette.isClassic) RoundedCornerShape(14.dp) else CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.onPrimary,
                    ),
                ) {
                    Text(
                        text = if (state.busy) "登录并同步中…" else "登录并同步课表",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                }
                TextButton(
                    onClick = { context.startActivity(Intent(context, SchoolPortalActivity::class.java)) },
                    enabled = !state.busy,
                ) {
                    Text("打不开或需要验证码？使用教务网页版", fontSize = 12.sp, color = palette.textSecondary)
                }
                TextButton(
                    onClick = { updateController.triggerCheck(manual = true) },
                    enabled = !updateController.checking,
                ) {
                    val remote = updateController.availableUpdate
                    Text(
                        when {
                            updateController.checking -> "正在检查新版本…"
                            remote != null -> "发现新版本 v${remote.displayVersionName} · 点击下载更新"
                            else -> "当前版本 v${updateController.localDisplayVersionName} · 检查更新"
                        },
                        fontSize = 12.sp,
                        style = TabularNumberStyle,
                        color = if (remote != null) palette.primary else palette.textMuted,
                    )
                }
                if (state.vaultProblem) {
                    TextButton(onClick = model::logout, enabled = !state.busy) { Text("重置登录") }
                }
                Surface(
                    shape = RoundedCornerShape(if (palette.isClassic) 12.dp else 16.dp),
                    color = palette.surfaceContainerLow,
                    border = if (palette.isClassic) BorderStroke(0.6.dp, palette.outlineVariant) else null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = AppIcons.Info,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "非官方第三方开源客户端说明",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                            )
                        }
                        Text(
                            "• 本软件为个人学习开源工具，非安徽理工大学官方应用。\n" +
                                "• 零中转服务器：仅凭本人账号在本地直连学校系统，凭据经 Android Keystore 硬件加密存于本机。\n" +
                                "• 课表、成绩及考场安排最终请以学校官方教务系统为准。",
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = palette.textSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekTimeline(
    preview: WeekPreview,
    now: ZonedDateTime,
    bottomClearance: Dp,
    onCourse: (SchoolCourse) -> Unit,
    onEdit: (SchoolCourse) -> Unit,
    modifier: Modifier,
    // 实验版专用：画布铺满可视区（含悬浮胶囊下方）+ 底部 Spacer 避让，
    // 使粉彩课程块能真正滑过胶囊下方，Haze 才有内容可采样。默认 false，原两套风格行为不变。
    expressiveScroll: Boolean = false,
    // Expressive 皮肤标识：仅影响“今天”异形徽章与课程块圆角，默认 false。
    expressiveStyle: Boolean = false,
) {
    val palette = LocalAppPalette.current
    // 用户在设置里调的课表字号倍率（默认 1.0，只影响格子内文字）
    val gridScale = LocalTimetableFontScale.current
    // 每门课的自定义颜色（按课程名映射）
    val colorOverrides = LocalCourseColorOverrides.current
    val first = preview.semester.start
        .with(TemporalAdjusters.previousOrSame(preview.semester.weekStart))
        .plusWeeks((preview.week - 1).toLong())
    val today = now.toLocalDate()
    val nowMinutes = now.hour * 60 + now.minute
    val endMinutes = remember(preview.courses, nowMinutes) {
        resolveTimelineEndMinutes(preview.courses, nowMinutes)
    }
    val hourLabels = remember(endMinutes) { timelineHourLabels(endMinutes) }
    val showNowLine = nowMinutes in TIMELINE_START_MINUTES..endMinutes
    val nowFraction = if (showNowLine) timelineFraction(nowMinutes, endMinutes) else -1f

    // Clamp fontScale slightly inside the dense 7-column timetable grid so large system fonts don't burst narrow cells.
    val baseDensity = LocalDensity.current
    val gridDensity = remember(baseDensity) {
        Density(baseDensity.density, fontScale = baseDensity.fontScale.coerceAtMost(1.08f))
    }

    CompositionLocalProvider(LocalDensity provides gridDensity) {
        Column(modifier.fillMaxWidth().background(palette.background)) {
            // Day-of-week header bar
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .padding(top = 5.dp, bottom = 6.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(40.dp), contentAlignment = Alignment.Center) {
                    Text("时间", fontSize = 9.5.sp.scaledBy(gridScale), color = palette.textMuted)
                }
                repeat(7) { day ->
                    val date = first.plusDays(day.toLong())
                    val isToday = date == today
                    Column(
                        Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            "周${"一二三四五六日"[date.dayOfWeek.value - 1]}",
                            fontSize = 10.sp.scaledBy(gridScale),
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                            color = if (isToday) palette.primary else palette.textSecondary,
                        )
                        Box(
                            Modifier
                                .padding(top = 2.dp)
                                .clip(
                                    when {
                                        !isToday -> if (palette.isClassic) {
                                            RoundedCornerShape(10.dp)
                                        } else if (expressiveStyle) {
                                            RoundedCornerShape(10.dp)
                                        } else {
                                            CircleShape
                                        }
                                        // Expressive：今天用官方 MaterialShapes 异形几何徽章
                                        expressiveStyle -> MaterialShapes.Cookie7Sided.toShape()
                                        palette.isClassic -> RoundedCornerShape(10.dp)
                                        else -> CircleShape
                                    },
                                )
                                .background(if (isToday) palette.primary else Color.Transparent)
                                .padding(
                                    horizontal = if (isToday && expressiveStyle) 9.dp else 7.dp,
                                    vertical = if (isToday && expressiveStyle) 3.5.dp else 2.5.dp,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "${date.monthValue}/${date.dayOfMonth}",
                                fontSize = 10.sp.scaledBy(gridScale),
                                lineHeight = 11.sp.scaledBy(gridScale),
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                                style = TabularNumberStyle.copy(
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    lineHeightStyle = LineHeightStyle(
                                        alignment = LineHeightStyle.Alignment.Center,
                                        trim = LineHeightStyle.Trim.Both,
                                    ),
                                ),
                                color = if (isToday) palette.onPrimary else palette.textMuted,
                            )
                        }
                    }
                }
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = palette.outlineVariant.copy(alpha = if (palette.isClassic) 1f else 0.45f),
            )

            // Adaptive 08:00-22:00 full-day grid
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val metrics = if (expressiveScroll) {
                    expressiveTimelineGridMetrics(
                        availableHeight = maxHeight,
                        bottomClearance = bottomClearance,
                        scrollComfortHeight = SCROLL_COMFORT_GRID_HEIGHT,
                    )
                } else {
                    computeTimelineGridMetrics(
                        availableHeight = maxHeight,
                        bottomClearance = bottomClearance,
                        minComfortHeight = MIN_COMFORT_GRID_HEIGHT,
                        scrollComfortHeight = SCROLL_COMFORT_GRID_HEIGHT,
                    )
                }
                val gridCanvasHeight = metrics.canvasHeight
                val scrollModifier = if (metrics.needsScroll) {
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                } else {
                    Modifier.fillMaxSize()
                }
                val isWideCols = maxWidth >= 600.dp
                val dayColWidth = ((maxWidth - 44.dp) / 7f).coerceAtLeast(1.dp)

                Column(scrollModifier) {
                    // 画布上下各留半个标签高，让 08:00 / 21:00 的刻度正好压在自己的网格线上且不出界。
                    val labelHeight = with(LocalDensity.current) { 18.sp.toDp() }
                    val totalHeight = (gridCanvasHeight - labelHeight).coerceAtLeast(120.dp)
                    val origin = labelHeight / 2

                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(gridCanvasHeight)
                            .padding(end = 4.dp),
                    ) {
                        // Left time axis：08:00—21:00（存在更晚课时自动延展到 22:00）
                        Box(Modifier.width(40.dp).fillMaxHeight()) {
                            hourLabels.forEach { hourOfDay ->
                                Box(
                                    Modifier
                                        .offset(
                                            y = origin + totalHeight * timelineFraction(hourOfDay * 60, endMinutes) - labelHeight / 2,
                                        )
                                        .fillMaxWidth()
                                        .height(labelHeight),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        "%02d:00".format(hourOfDay),
                                        fontSize = 9.sp.scaledBy(gridScale),
                                        lineHeight = 11.sp.scaledBy(gridScale),
                                        style = TabularNumberStyle,
                                        color = palette.textMuted,
                                    )
                                }
                            }
                        }

                        // 7 day columns
                        repeat(7) { day ->
                            val date = first.plusDays(day.toLong())
                            val isToday = date == today
                            Box(Modifier.weight(1f).fillMaxHeight().clipToBounds()) {
                                Canvas(Modifier.fillMaxWidth().offset(y = origin).height(totalHeight)) {
                                    hourLabels.forEach { hourOfDay ->
                                        val y = size.height * timelineFraction(hourOfDay * 60, endMinutes)
                                        drawLine(palette.gridLine, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                                    }
                                    drawLine(palette.gridLine, Offset.Zero, Offset(0f, size.height), strokeWidth = 1f)
                                }

                                layoutDayCourses(preview.courses.filter { it.date == date }).forEach { placed ->
                                    val course = placed.course
                                    val startFrac = timelineFraction(course.start.toSecondOfDay() / 60, endMinutes)
                                    val endFrac = timelineFraction(course.end.toSecondOfDay() / 60, endMinutes)
                                    val token = courseColorFor(
                                        course.name,
                                        palette.isDark,
                                        uiStyle = if (palette.isClassic) UI_STYLE_CLASSIC else UI_STYLE_M3,
                                        overrideIndex = colorOverrides[course.name],
                                    )
                                    val blockH = (totalHeight * (endFrac - startFrac)).coerceAtLeast(24.dp)
                                    val roomLabel = course.rooms.firstOrNull().orEmpty()
                                    val isSplit = placed.columnCount > 1
                                    val positionModifier = if (isSplit) {
                                        val laneW = dayColWidth / placed.columnCount
                                        Modifier
                                            .offset(x = laneW * placed.column, y = origin + totalHeight * startFrac)
                                            .width(laneW)
                                    } else {
                                        Modifier
                                            .offset(y = origin + totalHeight * startFrac)
                                            .fillMaxWidth()
                                    }

                                    val blockCorner = RoundedCornerShape(
                                        when {
                                            palette.isClassic && isSplit -> 5.dp
                                            palette.isClassic -> 7.dp
                                            // Expressive：更饱满的 14dp 圆角（并排课略收到 10dp 防止互相粘连）
                                            expressiveStyle && isSplit -> 10.dp
                                            expressiveStyle -> 14.dp
                                            isSplit -> 6.dp
                                            else -> 9.dp
                                        },
                                    )
                                    val borderModifier = if (palette.isClassic && token.border != Color.Transparent) {
                                        Modifier.border(0.75.dp, token.border, blockCorner)
                                    } else {
                                        Modifier
                                    }

                                    val lineQuota = courseCellLineQuota(
                                        blockHeight = blockH,
                                        isWideCols = isWideCols,
                                        isSplit = isSplit,
                                    )

                                    Box(
                                        positionModifier
                                            .height(blockH)
                                            .padding(
                                                horizontal = if (isSplit) 1.dp else if (isWideCols) 3.dp else 1.5.dp,
                                                vertical = 1.dp,
                                            )
                                            .clip(blockCorner)
                                            .background(token.bg)
                                            .then(borderModifier)
                                            .combinedClickable(
                                                onClick = { onCourse(course) },
                                                onLongClickLabel = "编辑这次上课",
                                                onLongClick = { onEdit(course) },
                                            )
                                            .padding(
                                                horizontal = if (isSplit) 2.dp else if (isWideCols) 5.5.dp else 3.dp,
                                                vertical = if (isWideCols) 4.dp else 3.5.dp,
                                            ),
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalArrangement = if (roomLabel.isNotBlank()) Arrangement.SpaceBetween else Arrangement.Top,
                                        ) {
                                            Text(
                                                course.name,
                                                fontSize = when {
                                                    isSplit && !isWideCols -> 8.5.sp
                                                    isSplit -> 10.sp
                                                    isWideCols -> 11.5.sp
                                                    else -> 10.sp
                                                }.scaledBy(gridScale),
                                                lineHeight = 1.15.em,
                                                style = TextStyle(
                                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                ),
                                                fontWeight = FontWeight.Bold,
                                                color = token.title,
                                                maxLines = lineQuota.titleMaxLines,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .weight(1f, fill = false),
                                            )
                                            if (roomLabel.isNotBlank()) {
                                                Text(
                                                    roomLabel,
                                                    fontSize = when {
                                                        isSplit && !isWideCols -> 7.5.sp
                                                        isSplit -> 9.sp
                                                        isWideCols -> 10.sp
                                                        else -> 8.8.sp
                                                    }.scaledBy(gridScale),
                                                    lineHeight = 1.15.em,
                                                    style = TextStyle(
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                    ),
                                                    fontWeight = FontWeight.Medium,
                                                    color = token.title.copy(alpha = if (palette.isDark) 0.90f else 0.85f),
                                                    maxLines = lineQuota.roomMaxLines,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(top = 2.dp),
                                                )
                                            }
                                        }

                                        if (course.manual || course.localId != null) {
                                            val tagBg = when {
                                                palette.isClassic -> token.border
                                                palette.isDark -> Color.Black.copy(alpha = 0.35f)
                                                else -> Color.White.copy(alpha = 0.65f)
                                            }
                                            Box(
                                                Modifier
                                                    .align(Alignment.TopEnd)
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(tagBg)
                                                    .padding(horizontal = 3.dp, vertical = 0.5.dp),
                                            ) {
                                                Text(
                                                    if (course.manual) "自" else "调",
                                                    fontSize = 8.sp,
                                                    lineHeight = 9.sp,
                                                    style = TextStyle(
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                    ),
                                                    fontWeight = FontWeight.Bold,
                                                    color = token.title,
                                                )
                                            }
                                        }
                                    }
                                }

                                // Real-time current-time pointer
                                if (isToday && showNowLine) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .offset(y = origin + totalHeight * nowFraction - 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(palette.nowPointer),
                                        )
                                        Box(
                                            Modifier
                                                .weight(1f)
                                                .height(1.6.dp)
                                                .background(palette.nowPointer),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (metrics.bottomSpacer > 0.dp) {
                        Spacer(Modifier.height(metrics.bottomSpacer))
                    }
                }
            }
        }
    }
}
