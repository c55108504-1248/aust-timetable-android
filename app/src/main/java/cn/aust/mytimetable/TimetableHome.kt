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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import cn.aust.mytimetable.school.SchoolCourse
import cn.aust.mytimetable.school.SchoolViewModel
import cn.aust.mytimetable.school.WeekPreview
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private enum class AppTab(val label: String, val icon: ImageVector) {
    TIMETABLE("课表", AppIcons.CalendarMonth),
    GRADES("成绩", AppIcons.School),
    FREE_ROOMS("空教室", AppIcons.MeetingRoom),
    EXAMS("考试", AppIcons.EventNote),
    SECOND_CLASS("二课", AppIcons.QrCodeScanner),
}

private val MIN_COMFORT_GRID_HEIGHT = 500.dp
private val SCROLL_COMFORT_GRID_HEIGHT = 540.dp

@Composable
fun TimetableHome(model: SchoolViewModel) {
    val prefs = LocalContext.current.getSharedPreferences("appearance", Context.MODE_PRIVATE)
    var mode by rememberSaveable { mutableStateOf(prefs.getString("mode", "system") ?: "system") }
    val state = model.state
    val updateController = rememberAppUpdateController()
    TimetableTheme(mode) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize()) {
                if (!state.initialized) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                } else AnimatedContent(targetState = state.signedIn, transitionSpec = {
                    val direction = if (targetState) AnimatedContentTransitionScope.SlideDirection.Left else AnimatedContentTransitionScope.SlideDirection.Right
                    slideIntoContainer(direction, tween(300)) togetherWith slideOutOfContainer(direction, tween(300))
                }, label = "accountNavigation") { signedIn ->
                    if (signedIn) SignedInWorkspace(model, mode, updateController) { value ->
                        mode = value
                        prefs.edit().putString("mode", value).apply()
                    } else LoginPage(model, updateController)
                }
                AppUpdateOverlays(updateController)
            }
        }
    }
}

@Composable
private fun SignedInWorkspace(
    model: SchoolViewModel,
    mode: String,
    updateController: AppUpdateController,
    changeMode: (String) -> Unit,
) {
    val palette = LocalAppPalette.current
    val context = LocalContext.current
    var activeTabName by rememberSaveable { mutableStateOf(AppTab.TIMETABLE.name) }
    val activeTab = remember(activeTabName) { AppTab.entries.firstOrNull { it.name == activeTabName } ?: AppTab.TIMETABLE }
    var secondClassMounted by rememberSaveable { mutableStateOf(false) }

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

    // Lazy load campus tabs when selected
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
                BoxWithConstraints(Modifier.fillMaxSize().background(palette.bgPage)) {
                    val isTabletLayout = maxWidth >= 600.dp

                    val mainContent: @Composable (Modifier) -> Unit = { contentModifier ->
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
                                    updateController = updateController,
                                    onBack = { settings = false },
                                    onChooseSemester = { chooseSemester = true },
                                    onChangeMode = changeMode,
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
                                    // Keep SecondClassTab alive in composition once visited so login session persists across tab switches.
                                    if (secondClassMounted) {
                                        val secondActive = activeTab == AppTab.SECOND_CLASS
                                        SecondClassTab(
                                            visible = secondActive,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .zIndex(if (secondActive) 1f else 0f)
                                                .alpha(if (secondActive) 1f else 0f),
                                        )
                                    }

                                    when (activeTab) {
                                        AppTab.TIMETABLE -> {
                                            TimetableTabContent(
                                                model = model,
                                                pager = pager,
                                                now = now,
                                                hasAvailableUpdate = updateController.availableUpdate != null,
                                                onChooseWeek = { chooseWeek = true },
                                                onGoToWeek = goToWeek,
                                                onAddCourse = { editCourse = null; editing = true },
                                                onOpenSettings = { settings = true },
                                                onCourseClick = { detail = it },
                                                onCourseLongClick = {
                                                    if (!state.busy && state.viewingCurrent) {
                                                        editCourse = it
                                                        editing = true
                                                    }
                                                },
                                                modifier = Modifier.fillMaxSize().zIndex(2f),
                                            )
                                        }
                                        AppTab.GRADES -> {
                                            GradesTab(
                                                report = state.gradeReport,
                                                loading = state.gradesLoading,
                                                error = state.gradesError,
                                                onRefresh = { model.loadGrades(force = true) },
                                                modifier = Modifier.fillMaxSize().zIndex(2f),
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
                                                modifier = Modifier.fillMaxSize().zIndex(2f),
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
                                                modifier = Modifier.fillMaxSize().zIndex(2f),
                                            )
                                        }
                                        AppTab.SECOND_CLASS -> Unit
                                    }
                                }
                            }
                        }
                    }

                    if (isTabletLayout) {
                        // Tablet & Foldables Unfolded: Left NavigationRail + Main Content
                        Row(Modifier.fillMaxSize()) {
                            if (!settings) {
                                NavigationRail(
                                    containerColor = palette.bgSurface,
                                    modifier = Modifier.fillMaxHeight(),
                                    windowInsets = WindowInsets.safeDrawing.only(
                                        WindowInsetsSides.Top + WindowInsetsSides.Bottom + WindowInsetsSides.Start,
                                    ),
                                    header = {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White)
                                                    .border(0.6.dp, palette.borderSubtle, CircleShape)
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
                                    },
                                ) {
                                    AppTab.entries.forEach { tab ->
                                        val selected = activeTab == tab
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { activeTabName = tab.name },
                                            icon = { Icon(tab.icon, contentDescription = tab.label, modifier = Modifier.size(22.dp)) },
                                            label = { Text(tab.label, fontSize = 11.sp, maxLines = 1) },
                                            colors = NavigationRailItemDefaults.colors(
                                                selectedIconColor = palette.accent,
                                                selectedTextColor = palette.accent,
                                                indicatorColor = palette.accentSoft,
                                                unselectedIconColor = palette.textMuted,
                                                unselectedTextColor = palette.textMuted,
                                            ),
                                        )
                                    }
                                }
                                VerticalDivider(thickness = 0.6.dp, color = palette.borderSubtle)
                            }
                            mainContent(
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .windowInsetsPadding(
                                        WindowInsets.safeDrawing.only(
                                            WindowInsetsSides.Top + WindowInsetsSides.Bottom + WindowInsetsSides.End +
                                                if (settings) WindowInsetsSides.Start else WindowInsetsSides.End,
                                        ),
                                    ),
                            )
                        }
                    } else {
                        // Phone Portrait: Bottom 5-Tab NavigationBar
                        Scaffold(
                            containerColor = palette.bgPage,
                            bottomBar = {
                                if (!settings) {
                                    Column {
                                        HorizontalDivider(thickness = 0.5.dp, color = palette.borderSubtle)
                                        NavigationBar(
                                            containerColor = palette.bgSurface,
                                            tonalElevation = 0.dp,
                                        ) {
                                            AppTab.entries.forEach { tab ->
                                                val selected = activeTab == tab
                                                NavigationBarItem(
                                                    selected = selected,
                                                    onClick = { activeTabName = tab.name },
                                                    icon = { Icon(tab.icon, contentDescription = tab.label, modifier = Modifier.size(21.dp)) },
                                                    label = { Text(tab.label, fontSize = 11.sp, maxLines = 1) },
                                                    colors = NavigationBarItemDefaults.colors(
                                                        selectedIconColor = palette.accent,
                                                        selectedTextColor = palette.accent,
                                                        indicatorColor = palette.accentSoft,
                                                        unselectedIconColor = palette.textMuted,
                                                        unselectedTextColor = palette.textMuted,
                                                    ),
                                                )
                                            }
                                        }
                                    }
                                }
                            },
                        ) { padding ->
                            mainContent(Modifier.fillMaxSize().padding(padding))
                        }
                    }
                }
            }
        }

        // Dialogs & Overlays
        if (chooseSemester) {
            AlertDialog(
                onDismissRequest = { chooseSemester = false },
                title = { Text("切换学期") },
                text = {
                    Column(
                        Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        state.semesters.forEach { choice ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (choice.semester == semester) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth().clickable(enabled = !state.busy) {
                                    model.selectSemester(choice)
                                    chooseSemester = false
                                    settings = false
                                },
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(choice.semester.label, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        listOfNotNull(
                                            if (choice.key == state.currentKey) "当前学期" else null,
                                            if (choice.saved) "已保存" else "首次查看需联网",
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { chooseSemester = false }) { Text("关闭") } },
                dismissButton = { TextButton(onClick = model::loadSemesters, enabled = !state.busy) { Text("获取学校学期") } },
            )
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
                containerColor = MaterialTheme.colorScheme.surface,
                title = { Text("提示") },
                text = { Text(message) },
                confirmButton = { TextButton(onClick = model::dismissNotice) { Text("确认") } },
            )
        }

        state.backupPreview?.let { backup ->
            AlertDialog(
                onDismissRequest = model::cancelRestore,
                containerColor = MaterialTheme.colorScheme.surface,
                title = { Text("恢复这份备份？") },
                text = {
                    Column(
                        Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            "备份时间：${
                                Instant.ofEpochMilli(backup.createdAt)
                                    .atZone(ZoneId.of("Asia/Shanghai"))
                                    .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                            }",
                        )
                        Text("${backup.semesters.size} 个学期 · ${backup.courses} 次上课")
                        Text(backup.semesters.joinToString("\n"))
                        Text("将覆盖全部学期的课表和备注，备份后的修改将丢失。")
                    }
                },
                confirmButton = { TextButton(onClick = model::restoreBackup, enabled = !state.busy) { Text("确认恢复") } },
                dismissButton = { TextButton(onClick = model::cancelRestore, enabled = !state.busy) { Text("取消") } },
            )
        }

        if (chooseWeek && semester != null) {
            AlertDialog(
                onDismissRequest = { chooseWeek = false },
                title = { Text("选择周次") },
                text = {
                    Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                        (1..semester.weekCount).chunked(4).forEach { weeks ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                weeks.forEach { week ->
                                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                        WeekNumberButton(week, week == pager.currentPage + 1) {
                                            goToWeek(week)
                                            chooseWeek = false
                                        }
                                    }
                                }
                                repeat(4 - weeks.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                },
                confirmButton = { FilledTonalButton(onClick = { chooseWeek = false }) { Text("关闭") } },
            )
        }

        syncResult?.let { (title, reason) ->
            Dialog(onDismissRequest = { syncResult = null; model.dismissSyncNotice() }) {
                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
                    Column(
                        Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                        reason?.let {
                            Text(
                                it,
                                Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                                textAlign = TextAlign.Center,
                            )
                        }
                        FilledTonalButton(
                            onClick = { syncResult = null; model.dismissSyncNotice() },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("确认") }
                    }
                }
            }
        }

        detail?.let { course ->
            AlertDialog(
                onDismissRequest = { detail = null },
                title = { Text(course.name) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("${course.date}  周${"一二三四五六日"[course.date.dayOfWeek.value - 1]}")
                        Text("时间  ${course.start}—${course.end}")
                        Text("教师  ${course.teachers.joinToString("、")}")
                        Text("地点  ${course.rooms.joinToString("、").ifBlank { "待定" }}")
                        Text("备注  ${course.notes.ifBlank { "暂无" }}")
                        Text(
                            if (course.manual) "手动添加" else if (course.localId != null) "学校教务 · 已单独修改" else "学校教务",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                dismissButton = if (state.viewingCurrent && !state.busy) {
                    {
                        TextButton(onClick = {
                            val target = course
                            detail = null
                            editCourse = target
                            editing = true
                        }) { Text("编辑/调课") }
                    }
                } else null,
                confirmButton = { FilledTonalButton(onClick = { detail = null }) { Text("关闭") } },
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
    onChooseWeek: () -> Unit,
    onGoToWeek: (Int) -> Unit,
    onAddCourse: () -> Unit,
    onOpenSettings: () -> Unit,
    onCourseClick: (SchoolCourse) -> Unit,
    onCourseLongClick: (SchoolCourse) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val state = model.state
    val semester = state.stored?.download?.semester
    val preview = state.stored?.week((pager.settledPage + 1).coerceAtMost(semester?.weekCount ?: 1))

    Column(modifier.background(palette.bgPage)) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(palette.bgSurface)
                .padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    preview?.let { "第 ${it.week} 周 ▾" } ?: "安理课表",
                    Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(enabled = preview != null, onClick = onChooseWeek)
                        .padding(vertical = 4.dp, horizontal = 4.dp),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1,
                )
                if (state.viewingCurrent) {
                    HeaderButton("本周", enabled = semester?.weekAt(now.toLocalDate()) != null) {
                        semester?.weekAt(now.toLocalDate())?.let(onGoToWeek)
                    }
                }
                Spacer(Modifier.weight(1f))
                if (state.viewingCurrent) HeaderButton("＋", enabled = semester != null && !state.busy, onClick = onAddCourse)
                if (state.viewingCurrent) HeaderButton("同步", enabled = !state.busy && !state.storageProblem) {
                    model.readCurrent()
                }
                Box {
                    HeaderButton("设置", onClick = onOpenSettings)
                    if (hasAvailableUpdate) {
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 2.dp, end = 2.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(palette.danger),
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!state.viewingCurrent) {
                    Text(semester?.label.orEmpty(), fontSize = 11.sp, color = palette.accent, fontWeight = FontWeight.Medium)
                }
                preview?.let {
                    val range = it.semester.range(it.week)
                    Text(
                        "${range.start.format(DateTimeFormatter.ofPattern("M.d"))}—${range.end.format(DateTimeFormatter.ofPattern("M.d"))}",
                        fontSize = 11.sp,
                        color = palette.textMuted,
                    )
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = palette.borderSubtle)

        if (state.busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth(), color = palette.accent)
            Text(
                if (state.status == "登录中…") "登录中…" else state.status,
                Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                fontSize = 11.sp,
                color = palette.textSecondary,
            )
        }

        if (preview == null) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(state.status, color = palette.textSecondary)
                    if (state.signedIn && !state.busy) {
                        Button(onClick = { model.readCurrent() }) { Text("同步整学期课表") }
                    }
                }
            }
        } else {
            HorizontalPager(state = pager, modifier = Modifier.weight(1f), beyondViewportPageCount = 1) { page ->
                state.stored?.week(page + 1)?.let { weekPreview ->
                    WeekTimeline(
                        preview = weekPreview,
                        now = now,
                        onCourse = onCourseClick,
                        onEdit = onCourseLongClick,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        if (state.signedIn && state.viewingCurrent && state.businesses.size > 1) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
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
    updateController: AppUpdateController,
    onBack: () -> Unit,
    onChooseSemester: () -> Unit,
    onChangeMode: (String) -> Unit,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onOpenPortal: () -> Unit,
    onLogout: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val remoteUpdate = updateController.availableUpdate
    Box(
        Modifier.fillMaxSize().background(palette.bgPage),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            FilledTonalButton(onClick = onBack) { Text("‹ 返回课表") }
            Text("设置", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.bgSurface,
                border = BorderStroke(0.6.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("学期切换", style = MaterialTheme.typography.titleMedium)
                    FilledTonalButton(
                        onClick = onChooseSemester,
                        enabled = !state.busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(semesterLabel ?: "选择学期", textAlign = TextAlign.Center)
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.bgSurface,
                border = BorderStroke(0.6.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("外观主题", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 4.dp))
                    listOf("light" to "浅色模式", "dark" to "深色模式", "system" to "跟随系统").forEach { (value, label) ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .selectable(selected = mode == value, role = Role.RadioButton, onClick = { onChangeMode(value) })
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = mode == value, onClick = null)
                            Text(label, Modifier.padding(start = 12.dp))
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.bgSurface,
                border = BorderStroke(0.6.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("备份与互通（兼容鸿蒙版 JSON）", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        FilledTonalButton(
                            onClick = onExportBackup,
                            enabled = !state.busy && state.stored != null && !state.storageProblem,
                            modifier = Modifier.weight(1f),
                        ) { Text("导出备份") }
                        FilledTonalButton(
                            onClick = onRestoreBackup,
                            enabled = !state.busy,
                            modifier = Modifier.weight(1f),
                        ) { Text("恢复备份") }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.bgSurface,
                border = BorderStroke(0.6.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("版本与更新", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        if (remoteUpdate != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = palette.dangerSoft,
                            ) {
                                Text(
                                    "有新版 v${remoteUpdate.versionName}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.danger,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        } else {
                            Text(
                                "当前 v${updateController.localVersionName}",
                                fontSize = 12.sp,
                                color = palette.textMuted,
                            )
                        }
                    }
                    Text(
                        "自动从国内加速节点与 GitHub 同步检测新版，覆盖安装保留全部课表数据。",
                        fontSize = 12.sp,
                        color = palette.textMuted,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        FilledTonalButton(
                            onClick = { updateController.triggerCheck(manual = true) },
                            enabled = !updateController.checking,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                when {
                                    updateController.checking -> "正在检查…"
                                    remoteUpdate != null -> "查看新版 v${remoteUpdate.versionName}"
                                    else -> "检查更新"
                                },
                            )
                        }
                        FilledTonalButton(
                            onClick = { updateController.openUrl(AppUpdateChecker.GITHUB_RELEASES_LATEST_PAGE) },
                            modifier = Modifier.weight(1f),
                        ) { Text("GitHub 发布页") }
                    }
                }
            }

            OutlinedButton(
                onClick = onOpenPortal,
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("打开教务网页版核对") }

            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())

            OutlinedButton(
                onClick = onLogout,
                enabled = state.signedIn || state.vaultProblem,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.danger),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("退出当前账号") }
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
            .background(palette.bgPage)
            .safeDrawingPadding()
            .imePadding(),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.bgSurface,
            border = BorderStroke(0.8.dp, palette.borderSubtle),
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(0.8.dp, palette.borderSubtle, CircleShape)
                        .padding(4.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_aust_logo),
                        contentDescription = "安理课表",
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Text("安理课表", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                Text(
                    "第三方开源课表工具（非官方）· 手机与平板双端自适应",
                    fontSize = 12.sp,
                    color = palette.textMuted,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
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
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                ) {
                    Text(if (state.busy) "登录并同步中…" else "登录并同步课表", color = Color.White, fontWeight = FontWeight.Bold)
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
                            remote != null -> "发现新版本 v${remote.versionName} · 点击下载更新"
                            else -> "当前版本 v${updateController.localVersionName} · 检查更新"
                        },
                        fontSize = 12.sp,
                        color = if (remote != null) palette.accent else palette.textMuted,
                    )
                }
                if (state.vaultProblem) {
                    TextButton(onClick = model::logout, enabled = !state.busy) { Text("重置登录") }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.bgElevated,
                    border = BorderStroke(0.6.dp, palette.borderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            "非官方第三方开源客户端说明",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                        )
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
    onCourse: (SchoolCourse) -> Unit,
    onEdit: (SchoolCourse) -> Unit,
    modifier: Modifier,
) {
    val palette = LocalAppPalette.current
    val first = preview.semester.start
        .with(TemporalAdjusters.previousOrSame(preview.semester.weekStart))
        .plusWeeks((preview.week - 1).toLong())
    val today = now.toLocalDate()
    val nowMinutes = now.hour * 60 + now.minute
    val showNowLine = nowMinutes in 480..1320
    val nowFraction = if (showNowLine) timelineFraction(nowMinutes - 480) else -1f

    // Clamp fontScale slightly inside the dense 7-column timetable grid so large system fonts don't burst narrow cells.
    val baseDensity = LocalDensity.current
    val gridDensity = remember(baseDensity) {
        Density(baseDensity.density, fontScale = baseDensity.fontScale.coerceAtMost(1.08f))
    }

    CompositionLocalProvider(LocalDensity provides gridDensity) {
        Column(modifier.fillMaxWidth().background(palette.bgPage)) {
            // Day-of-week header bar
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(palette.bgSurface)
                    .padding(top = 4.dp, bottom = 5.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(40.dp), contentAlignment = Alignment.Center) {
                    Text("时间", fontSize = 9.sp, color = palette.textMuted)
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
                            fontSize = 10.sp,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                            color = if (isToday) palette.accent else palette.textSecondary,
                        )
                        Box(
                            Modifier
                                .padding(top = 2.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isToday) palette.todayBg else Color.Transparent)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "${date.monthValue}/${date.dayOfMonth}",
                                fontSize = 10.sp,
                                lineHeight = 11.sp,
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                style = TextStyle(
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    lineHeightStyle = LineHeightStyle(
                                        alignment = LineHeightStyle.Alignment.Center,
                                        trim = LineHeightStyle.Trim.Both,
                                    ),
                                ),
                                color = if (isToday) palette.todayText else palette.textMuted,
                            )
                        }
                    }
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = palette.borderSubtle)

            // Adaptive 08:00-22:00 full-day grid:
            // - >= 500.dp height (phone portrait / tablet portrait): single-screen zero-scroll fit
            // - < 500.dp height (tablet landscape / split-screen): auto verticalScroll with 540.dp comfort height
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val needsScroll = maxHeight < MIN_COMFORT_GRID_HEIGHT
                val gridCanvasHeight = if (needsScroll) SCROLL_COMFORT_GRID_HEIGHT else maxHeight
                val scrollModifier = if (needsScroll) {
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                } else {
                    Modifier.fillMaxSize()
                }
                val isWideCols = maxWidth >= 600.dp
                val dayColWidth = ((maxWidth - 44.dp) / 7f).coerceAtLeast(1.dp)

                Box(scrollModifier) {
                    val labelHeight = with(LocalDensity.current) { 18.sp.toDp() }
                    val topPad = 4.dp
                    val bottomPad = 8.dp
                    val totalHeight = (gridCanvasHeight - labelHeight - topPad - bottomPad).coerceAtLeast(120.dp)
                    val origin = topPad + labelHeight / 2

                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(gridCanvasHeight)
                            .padding(end = 4.dp),
                    ) {
                        // Left time axis
                        Box(Modifier.width(40.dp).fillMaxHeight()) {
                            repeat(15) { hour ->
                                if (hour != 5) {
                                    Box(
                                        Modifier
                                            .offset(y = topPad + totalHeight * timelineFraction(hour * 60))
                                            .fillMaxWidth()
                                            .height(labelHeight),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            "%02d:00".format(hour + 8),
                                            fontSize = 9.sp,
                                            lineHeight = 11.sp,
                                            color = palette.textMuted,
                                        )
                                    }
                                }
                            }
                        }

                        // 7 day columns
                        repeat(7) { day ->
                            val date = first.plusDays(day.toLong())
                            val isToday = date == today
                            Box(Modifier.weight(1f).fillMaxHeight().clipToBounds()) {
                                Canvas(Modifier.fillMaxWidth().offset(y = origin).height(totalHeight)) {
                                    repeat(15) { hour ->
                                        if (hour != 5) {
                                            val y = size.height * timelineFraction(hour * 60)
                                            drawLine(palette.gridLine, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                                        }
                                    }
                                    drawLine(palette.gridLine, Offset.Zero, Offset(0f, size.height), strokeWidth = 1f)
                                }

                                layoutDayCourses(preview.courses.filter { it.date == date }).forEach { placed ->
                                    val course = placed.course
                                    val startFrac = timelineFraction(course.start.toSecondOfDay() / 60 - 480)
                                    val endFrac = timelineFraction(course.end.toSecondOfDay() / 60 - 480)
                                    val token = courseColorFor(course.name, palette.isDark)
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

                                    Box(
                                        positionModifier
                                            .height(blockH)
                                            .padding(
                                                horizontal = if (isSplit) 0.75.dp else if (isWideCols) 3.dp else 1.5.dp,
                                                vertical = 1.5.dp,
                                            )
                                            .clip(RoundedCornerShape(if (isSplit) 5.dp else 7.dp))
                                            .background(token.bg)
                                            .border(0.75.dp, token.border, RoundedCornerShape(if (isSplit) 5.dp else 7.dp))
                                            .combinedClickable(
                                                onClick = { onCourse(course) },
                                                onLongClickLabel = "编辑这次上课",
                                                onLongClick = { onEdit(course) },
                                            )
                                            .padding(
                                                horizontal = if (isSplit) 2.dp else if (isWideCols) 5.dp else 3.dp,
                                                vertical = 3.dp,
                                            ),
                                    ) {
                                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Top) {
                                            Text(
                                                course.name,
                                                fontSize = when {
                                                    isSplit && !isWideCols -> 8.2.sp
                                                    isSplit -> 10.sp
                                                    isWideCols -> 11.5.sp
                                                    else -> 9.8.sp
                                                },
                                                lineHeight = when {
                                                    isSplit && !isWideCols -> 9.8.sp
                                                    isSplit -> 12.sp
                                                    isWideCols -> 14.sp
                                                    else -> 12.sp
                                                },
                                                fontWeight = FontWeight.SemiBold,
                                                color = token.title,
                                                maxLines = if (isSplit && !isWideCols) 4 else 3,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                            if (roomLabel.isNotBlank()) {
                                                Text(
                                                    "@$roomLabel",
                                                    fontSize = when {
                                                        isSplit && !isWideCols -> 7.2.sp
                                                        isSplit -> 8.8.sp
                                                        isWideCols -> 10.sp
                                                        else -> 8.4.sp
                                                    },
                                                    lineHeight = when {
                                                        isSplit && !isWideCols -> 8.8.sp
                                                        isSplit -> 10.5.sp
                                                        isWideCols -> 12.sp
                                                        else -> 10.5.sp
                                                    },
                                                    color = token.meta,
                                                    maxLines = if (isSplit && !isWideCols) 1 else 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(top = 1.5.dp),
                                                )
                                            }
                                        }

                                        if (course.manual || course.localId != null) {
                                            Box(
                                                Modifier
                                                    .align(Alignment.TopEnd)
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(token.border)
                                                    .padding(horizontal = 3.dp, vertical = 0.5.dp),
                                            ) {
                                                Text(
                                                    if (course.manual) "自" else "调",
                                                    fontSize = 7.5.sp,
                                                    lineHeight = 8.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = token.title,
                                                )
                                            }
                                        }
                                    }
                                }

                                // Real-time red dot + horizontal current-time pointer (#EF4444)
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
                                                .background(palette.nowLine),
                                        )
                                        Box(
                                            Modifier
                                                .weight(1f)
                                                .height(1.6.dp)
                                                .background(palette.nowLine),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
