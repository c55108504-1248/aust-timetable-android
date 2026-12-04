package cn.aust.mytimetable

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.aust.mytimetable.school.*
import java.time.DayOfWeek
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CourseEditor(
    semester: Semester,
    original: SchoolCourse?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (List<SchoolCourse>, Boolean, (String?) -> Unit) -> Unit,
) {
    val palette = LocalAppPalette.current
    var name by remember { mutableStateOf(original?.name ?: "") }
    var teacher by remember { mutableStateOf(original?.teachers?.joinToString("、") ?: "") }
    var notes by remember { mutableStateOf(original?.notes ?: "") }
    var slots by remember {
        mutableStateOf(
            listOf(
                ScheduleSlot(
                    original?.let { semester.weekAt(it.date)?.let(::setOf) } ?: emptySet(),
                    original?.date?.dayOfWeek ?: DayOfWeek.MONDAY,
                    original?.start ?: LocalTime.of(8, 0),
                    original?.end ?: LocalTime.of(10, 0),
                    original?.rooms?.joinToString("、") ?: "",
                ),
            ),
        )
    }
    var weekPicker by remember { mutableStateOf<Int?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmation by remember { mutableStateOf<String?>(null) }
    var discard by remember { mutableStateOf(false) }
    var timePicker by remember { mutableStateOf<Pair<Int, Boolean>?>(null) }

    val colorEditor = LocalCourseColorEditor.current
    val colorOverrides = LocalCourseColorOverrides.current
    val initialColorIndex = remember(original?.name, colorOverrides) {
        original?.name?.let { colorOverrides[it] }
    }
    var selectedColorIndex by remember(original?.name) { mutableStateOf(initialColorIndex) }
    var colorDirty by remember(original?.name) { mutableStateOf(false) }

    val dirty = name != (original?.name ?: "") ||
        teacher != (original?.teachers?.joinToString("、") ?: "") ||
        notes != (original?.notes ?: "") ||
        colorDirty ||
        slots != listOf(
            ScheduleSlot(
                original?.let { semester.weekAt(it.date)?.let(::setOf) } ?: emptySet(),
                original?.date?.dayOfWeek ?: DayOfWeek.MONDAY,
                original?.start ?: LocalTime.of(8, 0),
                original?.end ?: LocalTime.of(10, 0),
                original?.rooms?.joinToString("、") ?: "",
            ),
        )
    val close = { if (!busy) { if (dirty) discard = true else onDismiss() } }

    fun submit(delete: Boolean = false) {
        error = null
        try {
            val expanded = if (delete) emptyList() else ManualSchedule.expand(semester, name, teacher, notes, slots)
            val courses = if (original != null && expanded.isNotEmpty()) {
                listOf(
                    expanded.single().copy(
                        lessonId = original.lessonId,
                        localId = original.localId,
                        manual = original.manual,
                        teachers = if (teacher == original.teachers.joinToString("、")) original.teachers else expanded.single().teachers,
                        rooms = if (slots.single().location == original.rooms.joinToString("、")) original.rooms else expanded.single().rooms,
                    ),
                )
            } else {
                expanded
            }
            onSave(courses, delete) { failure ->
                if (failure == null) {
                    if (!delete && colorDirty) {
                        colorEditor(name.trim(), selectedColorIndex)
                    }
                    onDismiss()
                } else {
                    error = failure
                }
            }
        } catch (e: SchoolFailure) {
            error = e.message
        }
    }

    val cardShape = RoundedCornerShape(if (palette.isClassic) 14.dp else 20.dp)
    val cardBorder = if (palette.isClassic) BorderStroke(0.6.dp, palette.outlineVariant) else null

    Box(Modifier.fillMaxSize()) {
        BackHandler { close() }
        Surface(Modifier.fillMaxSize(), color = palette.background) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
                // M3 Top App Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .background(palette.surface)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    M3HeaderIconButton(
                        icon = AppIcons.ArrowBack,
                        contentDescription = "返回",
                        enabled = !busy,
                        onClick = close,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (original == null) "添加课程" else "编辑这次上课",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    M3PrimaryPillButton(
                        label = if (busy) "保存中…" else "保存",
                        leadingIcon = if (busy) null else AppIcons.Check,
                        enabled = !busy,
                        onClick = { submit() },
                    )
                    Spacer(Modifier.width(6.dp))
                }
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = palette.outlineVariant.copy(alpha = if (palette.isClassic) 1f else 0.45f),
                )

                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Column(
                        Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // Section 1: 课程基本信息
                        Surface(
                            shape = cardShape,
                            color = palette.surface,
                            border = cardBorder,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    "课程基本信息",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.primary,
                                )
                                OutlinedTextField(
                                    value = name,
                                    onValueChange = { name = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !busy,
                                    label = { Text("课程名称") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                OutlinedTextField(
                                    value = teacher,
                                    onValueChange = { teacher = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !busy,
                                    label = { Text("教师") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                OutlinedTextField(
                                    value = notes,
                                    onValueChange = { notes = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !busy,
                                    label = { Text("备注（选填）") },
                                    minLines = 2,
                                    maxLines = 4,
                                    shape = RoundedCornerShape(14.dp),
                                )
                            }
                        }

                        // Section 2: 课程颜色（纯展示层：按课程名存首选项，不写数据库、不进备份）
                        Surface(
                            shape = cardShape,
                            color = palette.surface,
                            border = cardBorder,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    "课程颜色",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.primary,
                                )
                                Text(
                                    "按课程名生效：这门课在所有周次一起换色；「自动」= 继续按课名哈希分配。",
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    color = palette.textSecondary,
                                )
                                CourseColorPickerRow(
                                    courseName = name.ifBlank { "新课程" },
                                    currentIndex = selectedColorIndex,
                                    onPick = { picked ->
                                        selectedColorIndex = picked
                                        colorDirty = picked != initialColorIndex
                                    },
                                )
                            }
                        }

                        // Section 3: 上课安排
                        slots.forEachIndexed { index, slot ->
                            Surface(
                                shape = cardShape,
                                color = palette.surface,
                                border = cardBorder,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            "上课安排 ${if (slots.size > 1) index + 1 else ""}".trim(),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.primary,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (original == null && slots.size > 1) {
                                            M3TonalPillButton(
                                                label = "移除",
                                                enabled = !busy,
                                                containerColor = palette.urgentBg,
                                                contentColor = palette.urgentText,
                                                onClick = { slots = slots.filterIndexed { i, _ -> i != index } },
                                            )
                                        }
                                    }

                                    // Week picker trigger
                                    Surface(
                                        onClick = { weekPicker = index },
                                        enabled = !busy,
                                        shape = RoundedCornerShape(14.dp),
                                        color = palette.surfaceContainerLow,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = AppIcons.CalendarMonth,
                                                contentDescription = null,
                                                tint = palette.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text("上课周次", fontSize = 11.sp, color = palette.textMuted)
                                                Text(
                                                    text = if (slot.weeks.isEmpty()) "点击选择周次" else "第 ${slot.weeks.sorted().joinToString("、")} 周",
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    style = TabularNumberStyle,
                                                    color = if (slot.weeks.isEmpty()) palette.primary else palette.textPrimary,
                                                )
                                            }
                                            Icon(
                                                imageVector = AppIcons.ChevronRight,
                                                contentDescription = null,
                                                tint = palette.textMuted,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }

                                    // Segmented Day-of-Week Selector
                                    Surface(
                                        shape = CircleShape,
                                        color = palette.surfaceContainer,
                                        modifier = Modifier.fillMaxWidth().height(40.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxSize().padding(3.dp),
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            DayOfWeek.entries.forEach { day ->
                                                val selected = slot.day == day
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxHeight()
                                                        .clip(CircleShape)
                                                        .background(if (selected) palette.primary else Color.Transparent)
                                                        .clickable(enabled = !busy) {
                                                            slots = slots.toMutableList().also { it[index] = slot.copy(day = day) }
                                                        },
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        text = "一二三四五六日"[day.value - 1].toString(),
                                                        fontSize = 13.sp,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (selected) palette.onPrimary else palette.textSecondary,
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = slot.location,
                                        onValueChange = { value ->
                                            slots = slots.toMutableList().also { it[index] = slot.copy(location = value) }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        enabled = !busy,
                                        label = { Text("地点（选填）") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                    )

                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        listOf(true, false).forEach { start ->
                                            val time = if (start) slot.start else slot.end
                                            Surface(
                                                onClick = { timePicker = index to start },
                                                enabled = !busy,
                                                shape = RoundedCornerShape(14.dp),
                                                color = palette.surfaceContainerLow,
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = AppIcons.Schedule,
                                                        contentDescription = null,
                                                        tint = palette.primary,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(
                                                        text = "${if (start) "开始" else "结束"} $time",
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        style = TabularNumberStyle,
                                                        color = palette.textPrimary,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (original == null) {
                            FilledTonalButton(
                                onClick = { slots = slots + slots.last().copy(weeks = emptySet(), location = "") },
                                enabled = !busy,
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth().height(46.dp),
                            ) {
                                Icon(imageVector = AppIcons.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("添加一组上课安排", fontWeight = FontWeight.SemiBold)
                            }
                        }

                        if (original != null) {
                            OutlinedButton(
                                onClick = { confirmation = "delete" },
                                enabled = !busy,
                                shape = CircleShape,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.danger),
                                border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth().height(46.dp),
                            ) {
                                Icon(imageVector = AppIcons.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("删除这次上课", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        timePicker?.let { (index, start) ->
            val time = if (start) slots[index].start else slots[index].end
            val picker = rememberTimePickerState(initialHour = time.hour, initialMinute = time.minute, is24Hour = true)
            AlertDialog(
                onDismissRequest = { timePicker = null },
                shape = RoundedCornerShape(if (palette.isClassic) 22.dp else 28.dp),
                containerColor = palette.surfaceContainerHigh,
                title = { Text(if (start) "开始时间" else "结束时间", fontWeight = FontWeight.SemiBold) },
                text = { TimeInput(picker) },
                confirmButton = {
                    Button(
                        onClick = {
                            val value = LocalTime.of(picker.hour, picker.minute)
                            slots = slots.toMutableList().also { it[index] = if (start) it[index].copy(start = value) else it[index].copy(end = value) }
                            timePicker = null
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary,
                        ),
                    ) { Text("确认") }
                },
                dismissButton = {
                    TextButton(onClick = { timePicker = null }) {
                        Text("取消", color = palette.textSecondary)
                    }
                },
            )
        }

        weekPicker?.let { index ->
            var selected by remember(index) { mutableStateOf(slots[index].weeks) }
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val allWeeks = (1..semester.weekCount).toSet()
            val oddWeeks = allWeeks.filter { it % 2 == 1 }.toSet()
            val evenWeeks = allWeeks.filter { it % 2 == 0 }.toSet()

            ModalBottomSheet(
                onDismissRequest = { weekPicker = null },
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
                    Text(
                        text = if (original == null) "选择上课周次" else "选择周次",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                    )
                    if (original == null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                Triple("全选", selected == allWeeks) { selected = if (selected == allWeeks) emptySet() else allWeeks },
                                Triple("单周", selected == oddWeeks) { selected = oddWeeks },
                                Triple("双周", selected == evenWeeks) { selected = evenWeeks },
                            ).forEach { (label, active, onClick) ->
                                FilterChip(
                                    selected = active,
                                    onClick = onClick,
                                    label = { Text(label, fontSize = 12.5.sp) },
                                    leadingIcon = if (active) {
                                        { Icon(AppIcons.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else {
                                        null
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.secondaryContainer,
                                        selectedLabelColor = palette.onSecondaryContainer,
                                        selectedLeadingIconColor = palette.onSecondaryContainer,
                                    ),
                                )
                            }
                        }
                    }

                    (1..semester.weekCount).chunked(5).forEach { weeks ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            weeks.forEach { week ->
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    WeekNumberButton(week, week in selected) {
                                        selected = if (original != null) {
                                            setOf(week)
                                        } else if (week in selected) {
                                            selected - week
                                        } else {
                                            selected + week
                                        }
                                    }
                                }
                            }
                            repeat(5 - weeks.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = { weekPicker = null },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f).height(44.dp),
                        ) { Text("取消") }
                        Button(
                            onClick = {
                                slots = slots.toMutableList().also { it[index] = it[index].copy(weeks = selected) }
                                weekPicker = null
                            },
                            enabled = selected.isNotEmpty(),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary,
                            ),
                            modifier = Modifier.weight(1f).height(44.dp),
                        ) { Text("确认", fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }

        confirmation?.let {
            AlertDialog(
                onDismissRequest = { confirmation = null },
                shape = RoundedCornerShape(if (palette.isClassic) 22.dp else 28.dp),
                containerColor = palette.surfaceContainerHigh,
                title = { Text("删除这次上课？", fontWeight = FontWeight.SemiBold) },
                text = { Text("仅删除这次上课，不影响同课程的其他周次。", color = palette.textSecondary) },
                confirmButton = {
                    Button(
                        onClick = { confirmation = null; submit(delete = true) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.danger,
                            contentColor = if (palette.isDark) palette.surface else Color.White,
                        ),
                    ) { Text("确认删除") }
                },
                dismissButton = {
                    TextButton(onClick = { confirmation = null }) {
                        Text("取消", color = palette.textSecondary)
                    }
                },
            )
        }

        if (discard) {
            AlertDialog(
                onDismissRequest = { discard = false },
                shape = RoundedCornerShape(if (palette.isClassic) 22.dp else 28.dp),
                containerColor = palette.surfaceContainerHigh,
                title = { Text("放弃未保存的修改？", fontWeight = FontWeight.SemiBold) },
                confirmButton = {
                    Button(
                        onClick = onDismiss,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary,
                        ),
                    ) { Text("放弃") }
                },
                dismissButton = {
                    TextButton(onClick = { discard = false }) {
                        Text("继续编辑", color = palette.textSecondary)
                    }
                },
            )
        }

        error?.let { reason ->
            AlertDialog(
                onDismissRequest = { error = null },
                shape = RoundedCornerShape(if (palette.isClassic) 22.dp else 28.dp),
                containerColor = palette.surfaceContainerHigh,
                title = { Text("暂时无法保存", fontWeight = FontWeight.SemiBold) },
                text = { Text(reason, color = palette.textSecondary) },
                confirmButton = {
                    Button(
                        onClick = { error = null },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary,
                        ),
                    ) { Text("确认") }
                },
            )
        }
    }
}
