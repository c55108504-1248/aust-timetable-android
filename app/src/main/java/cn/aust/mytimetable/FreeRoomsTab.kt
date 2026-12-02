package cn.aust.mytimetable

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.aust.mytimetable.school.BuildingOccupancyDay
import cn.aust.mytimetable.school.CampusItem
import cn.aust.mytimetable.school.ClassroomOccupancy
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private data class SlotFilterOption(
    val id: String,
    val label: String,
    val unitIndices: List<Int>,
)

private val SlotFilters = listOf(
    SlotFilterOption("ALL", "全部教室", emptyList()),
    SlotFilterOption("U12", "1-2节空闲", listOf(0, 1)),
    SlotFilterOption("U34", "3-4节空闲", listOf(2, 3)),
    SlotFilterOption("U56", "5-6节空闲", listOf(4, 5)),
    SlotFilterOption("U78", "7-8节空闲", listOf(6, 7)),
    SlotFilterOption("U910", "9-10节空闲", listOf(8, 9)),
)

@Composable
internal fun FreeRoomsTab(
    campuses: List<CampusItem>,
    selectedCampusId: String,
    selectedBuildingId: String,
    selectedDate: LocalDate,
    occupancy: BuildingOccupancyDay?,
    loading: Boolean,
    error: String?,
    onSelectCampus: (String) -> Unit,
    onSelectBuilding: (String) -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    bottomClearance: Dp = 0.dp,
) {
    val palette = LocalAppPalette.current
    val focusManager = LocalFocusManager.current
    var slotFilterId by remember { mutableStateOf("ALL") }
    var roomSearch by remember { mutableStateOf("") }

    val today = remember { LocalDate.now(ZoneId.of("Asia/Shanghai")) }
    val buildings = remember(campuses, selectedCampusId) {
        campuses.firstOrNull { it.id == selectedCampusId }?.buildings
            ?: campuses.firstOrNull()?.buildings.orEmpty()
    }
    val filteredRooms = remember(occupancy, slotFilterId, roomSearch) {
        val rooms = occupancy?.rooms ?: return@remember emptyList()
        val option = SlotFilters.firstOrNull { it.id == slotFilterId } ?: SlotFilters.first()
        val keyword = roomSearch.trim().lowercase()
        rooms.filter { room ->
            val nameOk = keyword.isEmpty() || room.roomName.lowercase().contains(keyword)
            val slotOk = option.unitIndices.all { idx -> idx >= room.occupyUnits.size || !room.occupyUnits[idx] }
            nameOk && slotOk
        }
    }

    val dateLabel = when (selectedDate) {
        today -> "今天"
        today.plusDays(1) -> "明天"
        today.plusDays(2) -> "后天"
        else -> "${selectedDate.format(DateTimeFormatter.ofPattern("M.d"))} 周${"一二三四五六日"[selectedDate.dayOfWeek.value - 1]}"
    }

    Column(modifier.fillMaxSize().background(palette.background)) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("空教室查询", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                Text(
                    if (palette.isClassic) {
                        "绿格为空闲自习 · 蓝格为已占用（第1—10/12节）"
                    } else {
                        "绿格为空闲可自习 · 灰格为已占用（第 1—10/12 节）"
                    },
                    fontSize = 11.5.sp,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            M3TonalPillButton(
                label = if (loading) "查询中…" else "刷新",
                leadingIcon = AppIcons.Refresh,
                enabled = !loading,
                onClick = onRefresh,
            )
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = palette.outlineVariant.copy(alpha = if (palette.isClassic) 1f else 0.45f),
        )

        // Filters panel
        Box(
            modifier = Modifier.fillMaxWidth().background(palette.surface),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 960.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // M3 Segmented Pill Date Control
                Surface(
                    shape = CircleShape,
                    color = palette.surfaceContainer,
                    modifier = Modifier.fillMaxWidth().height(40.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .clickable { onSelectDate(selectedDate.minusDays(1)) }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = AppIcons.ChevronLeft,
                                    contentDescription = "前一天",
                                    tint = palette.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text("前一天", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = palette.primary)
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .shadow(
                                    elevation = if (palette.isDark) 2.dp else 1.dp,
                                    shape = CircleShape,
                                    clip = false,
                                )
                                .clip(CircleShape)
                                .background(palette.surface)
                                .clickable { onSelectDate(today) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "$selectedDate · $dateLabel",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = TabularNumberStyle,
                                color = palette.textPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .clickable { onSelectDate(selectedDate.plusDays(1)) }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("后一天", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = palette.primary)
                                Icon(
                                    imageVector = AppIcons.ChevronRight,
                                    contentDescription = "后一天",
                                    tint = palette.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                // Campus FilterChips
                if (campuses.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        campuses.forEach { campus ->
                            RoomFilterChip(
                                label = campus.name,
                                selected = campus.id == selectedCampusId,
                                onClick = { onSelectCampus(campus.id) },
                            )
                        }
                    }
                }

                // Building FilterChips
                if (buildings.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        buildings.forEach { building ->
                            RoomFilterChip(
                                label = building.name,
                                selected = building.id == selectedBuildingId,
                                onClick = { onSelectBuilding(building.id) },
                            )
                        }
                    }
                }

                // Time slot FilterChips (free accent when selected)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SlotFilters.forEach { opt ->
                        RoomFilterChip(
                            label = opt.label,
                            selected = slotFilterId == opt.id,
                            selectedBg = if (opt.id == "ALL") palette.secondaryContainer else palette.freeBg,
                            selectedFg = if (opt.id == "ALL") palette.onSecondaryContainer else palette.freeText,
                            onClick = { slotFilterId = opt.id },
                        )
                    }
                }

                // M3 Docked Search Bar
                Surface(
                    shape = CircleShape,
                    color = palette.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = AppIcons.Search,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (roomSearch.isEmpty()) {
                                Text(
                                    "筛选教室号（例如 204、B301）",
                                    fontSize = 13.5.sp,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = roomSearch,
                                onValueChange = { roomSearch = it },
                                singleLine = true,
                                cursorBrush = SolidColor(palette.primary),
                                textStyle = TabularNumberStyle.copy(
                                    fontSize = 14.sp,
                                    color = palette.textPrimary,
                                ),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (roomSearch.isNotEmpty()) {
                            IconButton(
                                onClick = { roomSearch = "" },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = AppIcons.Close,
                                    contentDescription = "清空搜索",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = palette.outlineVariant.copy(alpha = if (palette.isClassic) 1f else 0.45f),
        )

        if (!error.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.urgentBg)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(error, color = palette.urgentText, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text(
                    "重试",
                    color = palette.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !loading) { onRefresh() }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        // Results
        when {
            loading -> {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(modifier = Modifier.size(34.dp), color = palette.primary, strokeWidth = 3.dp)
                        Spacer(Modifier.height(10.dp))
                        Text("正在查询教室占用情况…", fontSize = 13.sp, color = palette.textSecondary)
                    }
                }
            }
            campuses.isEmpty() -> {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("尚未加载教学楼列表", fontSize = 15.sp, color = palette.textPrimary)
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = onRefresh,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary,
                            ),
                        ) {
                            Text("加载校区与空教室", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            filteredRooms.isEmpty() -> {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("当前筛选条件下没有符合的教室", fontSize = 14.sp, color = palette.textMuted)
                        Spacer(Modifier.height(6.dp))
                        Text("可尝试切换其他教学楼或放宽节次条件", fontSize = 12.sp, color = palette.textMuted)
                    }
                }
            }
            else -> {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val useTwoColumns = maxWidth >= 720.dp
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        LazyColumn(
                            modifier = Modifier.widthIn(max = 960.dp).fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 14.dp,
                                top = 10.dp,
                                end = 14.dp,
                                bottom = 10.dp + bottomClearance,
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            item(key = "count") {
                                Text(
                                    "共匹配 ${filteredRooms.size} 间教室",
                                    fontSize = 12.sp,
                                    style = TabularNumberStyle,
                                    color = palette.textSecondary,
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                )
                            }
                            if (useTwoColumns) {
                                val pairs = filteredRooms.chunked(2)
                                items(pairs.size, key = { idx -> "pair_$idx" }) { idx ->
                                    val pair = pairs[idx]
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        pair.forEach { room ->
                                            RoomOccupancyCard(room, occupancy?.maxUnit ?: 10, Modifier.weight(1f))
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            } else {
                                items(filteredRooms.size, key = { idx -> "${filteredRooms[idx].buildingName}_${filteredRooms[idx].roomName}_$idx" }) { idx ->
                                    RoomOccupancyCard(filteredRooms[idx], occupancy?.maxUnit ?: 10, Modifier.fillMaxWidth())
                                }
                            }
                            item(key = "bottom") { Spacer(Modifier.height(16.dp)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomFilterChip(
    label: String,
    selected: Boolean,
    selectedBg: Color? = null,
    selectedFg: Color? = null,
    onClick: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val bg = selectedBg ?: palette.secondaryContainer
    val fg = selectedFg ?: palette.onSecondaryContainer
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                style = TabularNumberStyle,
            )
        },
        leadingIcon = if (selected) {
            {
                Icon(
                    imageVector = AppIcons.Check,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
            }
        } else {
            null
        },
        shape = RoundedCornerShape(10.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = bg,
            selectedLabelColor = fg,
            selectedLeadingIconColor = fg,
            containerColor = palette.surface,
            labelColor = palette.textSecondary,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = palette.outlineVariant,
            selectedBorderColor = Color.Transparent,
        ),
    )
}

@Composable
private fun RoomOccupancyCard(room: ClassroomOccupancy, maxUnit: Int, modifier: Modifier = Modifier) {
    val palette = LocalAppPalette.current
    val unitLimit = maxOf(room.occupyUnits.size, maxUnit.coerceIn(1, 14)).coerceAtMost(14)
    val units = List(unitLimit) { idx -> if (idx < room.occupyUnits.size) room.occupyUnits[idx] else false }

    Surface(
        shape = RoundedCornerShape(if (palette.isClassic) 12.dp else 20.dp),
        color = palette.surface,
        border = if (palette.isClassic) BorderStroke(0.6.dp, palette.outlineVariant) else null,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    room.roomName,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    style = TabularNumberStyle,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                val meta = buildString {
                    if (room.roomType.isNotBlank()) append("${room.roomType} · ")
                    append("容量 ${room.roomCapacity.ifBlank { "-" }}")
                }
                Text(
                    text = meta,
                    fontSize = 11.5.sp,
                    style = TabularNumberStyle,
                    color = palette.textSecondary,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.5.dp),
            ) {
                units.forEachIndexed { idx, occupied ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp)
                            .clip(RoundedCornerShape(if (palette.isClassic) 5.dp else 7.dp))
                            .background(if (occupied) palette.occupiedBg else palette.freeBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "${idx + 1}",
                            fontSize = 10.5.sp,
                            fontWeight = if (occupied) FontWeight.Normal else FontWeight.Bold,
                            style = TabularNumberStyle,
                            color = if (occupied) palette.occupiedText else palette.freeText,
                        )
                    }
                }
            }
        }
    }
}
