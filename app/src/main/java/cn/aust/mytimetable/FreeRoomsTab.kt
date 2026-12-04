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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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

/**
 * 空教室查询页。
 *
 * 版式要点（本轮重做）：
 * 1. **整页只有一个 LazyColumn**，标题、日期、校区、楼栋、节次、搜索框全部是列表项，
 *    手指在教室卡片上下拖时，头部会跟着一起滑走，一屏能多露出 3—4 间教室；
 * 2. 头部高度按「一屏 2 行 chip + 1 行搜索」压到最紧，副标题与图例合并成一行；
 * 3. 格子配色不再占一整行，收进搜索框右侧的图标下拉，选完即生效。
 */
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
    roomColorTheme: String = DEFAULT_ROOM_COLOR_THEME,
    onSelectRoomColorTheme: (String) -> Unit = {},
) {
    val palette = LocalAppPalette.current
    val roomTheme = roomColorThemeById(roomColorTheme)
    val roomColors = resolveRoomColors(roomTheme, palette)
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

    BoxWithConstraints(modifier.fillMaxSize().background(palette.background)) {
        val useTwoColumns = maxWidth >= 720.dp
        LazyColumn(
            modifier = Modifier.widthIn(max = 960.dp).fillMaxSize().align(Alignment.TopCenter),
            contentPadding = PaddingValues(bottom = 6.dp + bottomClearance),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item(key = "title") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.surface)
                        .padding(start = 16.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "空教室查询",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    M3TonalPillButton(
                        label = if (loading) "查询中…" else "刷新",
                        leadingIcon = AppIcons.Refresh,
                        enabled = !loading,
                        onClick = onRefresh,
                    )
                }
            }

            item(key = "filters") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.surface)
                        .padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // 日期：前一天 / 当天 / 后一天，36dp 胶囊
                    Surface(
                        shape = CircleShape,
                        color = palette.surfaceContainer,
                        modifier = Modifier.fillMaxWidth().height(36.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .clickable { onSelectDate(selectedDate.minusDays(1)) }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = AppIcons.ChevronLeft,
                                        contentDescription = "前一天",
                                        tint = palette.primary,
                                        modifier = Modifier.size(17.dp),
                                    )
                                    Text("前一天", fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = palette.primary)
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
                                    fontSize = 12.5.sp,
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
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("后一天", fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = palette.primary)
                                    Icon(
                                        imageVector = AppIcons.ChevronRight,
                                        contentDescription = "后一天",
                                        tint = palette.primary,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (campuses.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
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

                    if (buildings.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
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

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        SlotFilters.forEach { opt ->
                            RoomFilterChip(
                                label = opt.label,
                                selected = slotFilterId == opt.id,
                                selectedBg = if (opt.id == "ALL") palette.secondaryContainer else roomColors.freeBg,
                                selectedFg = if (opt.id == "ALL") palette.onSecondaryContainer else roomColors.freeText,
                                onClick = { slotFilterId = opt.id },
                            )
                        }
                    }

                    // 搜索框 + 右侧「格子配色」下拉（原来单独占一整行的色板收进来了）
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = palette.surfaceContainerHigh,
                            modifier = Modifier.weight(1f).height(42.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize().padding(start = 14.dp, end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = AppIcons.Search,
                                    contentDescription = null,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(17.dp),
                                )
                                Spacer(Modifier.width(9.dp))
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    if (roomSearch.isEmpty()) {
                                        Text(
                                            "筛选教室号（204、B301）",
                                            fontSize = 13.sp,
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
                                            fontSize = 13.5.sp,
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
                                        modifier = Modifier.size(30.dp),
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.Close,
                                            contentDescription = "清空搜索",
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(17.dp),
                                        )
                                    }
                                }
                            }
                        }

                        RoomColorMenu(
                            roomTheme = roomTheme,
                            roomColors = roomColors,
                            palette = palette,
                            onSelect = onSelectRoomColorTheme,
                        )
                    }
                }
            }

            val buildingName = buildings.firstOrNull { it.id == selectedBuildingId }?.name.orEmpty()
            stickyHeader(key = "summary") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.background),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LegendDot(roomColors.freeBg, roomColors.freeText, "空闲")
                        Spacer(Modifier.width(10.dp))
                        LegendDot(roomColors.occupiedBg, roomColors.occupiedText, "占用")
                        Spacer(Modifier.width(10.dp))
                        Text(
                            listOfNotNull(
                                buildingName.takeIf { it.isNotBlank() },
                                dateLabel,
                            ).joinToString(" · "),
                            fontSize = 11.sp,
                            style = TabularNumberStyle,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            if (occupancy == null) "" else "共 ${filteredRooms.size} 间",
                            fontSize = 11.5.sp,
                            style = TabularNumberStyle,
                            color = palette.textSecondary,
                        )
                    }
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = palette.outlineVariant.copy(alpha = 0.35f),
                    )
                }
            }

            if (!error.isNullOrBlank()) {
                item(key = "error") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.urgentBg)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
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
            }

            when {
                loading -> item(key = "loading") {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(32.dp), color = palette.primary, strokeWidth = 3.dp)
                        Spacer(Modifier.height(10.dp))
                        Text("正在查询教室占用情况…", fontSize = 12.5.sp, color = palette.textSecondary)
                    }
                }

                campuses.isEmpty() -> item(key = "no_campus") {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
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

                filteredRooms.isEmpty() -> item(key = "empty") {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("当前筛选条件下没有符合的教室", fontSize = 14.sp, color = palette.textMuted)
                        Spacer(Modifier.height(6.dp))
                        Text("可尝试切换其他教学楼或放宽节次条件", fontSize = 12.sp, color = palette.textMuted)
                    }
                }

                useTwoColumns -> {
                    val pairs = filteredRooms.chunked(2)
                    items(pairs.size, key = { idx -> "pair_$idx" }) { idx ->
                        val pair = pairs[idx]
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            pair.forEach { room ->
                                RoomOccupancyCard(room, occupancy?.maxUnit ?: 10, roomColors, Modifier.weight(1f))
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }

                else -> items(
                    filteredRooms.size,
                    key = { idx -> "${filteredRooms[idx].buildingName}_${filteredRooms[idx].roomName}_$idx" },
                ) { idx ->
                    RoomOccupancyCard(
                        filteredRooms[idx],
                        occupancy?.maxUnit ?: 10,
                        roomColors,
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                    )
                }
            }

            item(key = "bottom") { Spacer(Modifier.height(10.dp)) }
        }
    }
}

/** 图例：小色块 + 名称，让「哪格能用」不用猜。 */
@Composable
private fun LegendDot(background: Color, content: Color, label: String) {
    val palette = LocalAppPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(width = 16.dp, height = 12.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(background),
            contentAlignment = Alignment.Center,
        ) {
            Text("1", fontSize = 7.sp, fontWeight = FontWeight.Bold, color = content)
        }
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 11.sp, color = palette.textSecondary)
    }
}

/** 搜索框右侧的「格子配色」下拉：色板不再单独占一行。 */
@Composable
private fun RoomColorMenu(
    roomTheme: RoomColorTheme,
    roomColors: RoomColors,
    palette: AppPalette,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { expanded = true },
            shape = CircleShape,
            color = palette.surfaceContainerHigh,
            modifier = Modifier.size(42.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = AppIcons.GridView,
                    contentDescription = "格子配色",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(19.dp),
                )
                // 右下角两个小色点，直接提示当前这套配色
                Row(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 7.dp, bottom = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Box(Modifier.size(5.dp).clip(CircleShape).background(roomColors.freeBg))
                    Box(Modifier.size(5.dp).clip(CircleShape).background(roomColors.occupiedBg))
                }
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            RoomColorThemes.forEach { theme ->
                val colors = resolveRoomColors(theme, palette)
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                Box(Modifier.size(11.dp).clip(RoundedCornerShape(3.dp)).background(colors.freeBg))
                                Box(Modifier.size(11.dp).clip(RoundedCornerShape(3.dp)).background(colors.occupiedBg))
                            }
                            Spacer(Modifier.width(9.dp))
                            Text(
                                theme.title,
                                fontSize = 13.sp,
                                fontWeight = if (theme.id == roomTheme.id) FontWeight.Bold else FontWeight.Normal,
                                color = if (theme.id == roomTheme.id) palette.primary else palette.textPrimary,
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(theme.id)
                    },
                )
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
        shape = RoundedCornerShape(9.dp),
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
private fun RoomOccupancyCard(
    room: ClassroomOccupancy,
    maxUnit: Int,
    colors: RoomColors,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val unitLimit = maxOf(room.occupyUnits.size, maxUnit.coerceIn(1, 14)).coerceAtMost(14)
    val units = List(unitLimit) { idx -> if (idx < room.occupyUnits.size) room.occupyUnits[idx] else false }

    Surface(
        shape = RoundedCornerShape(if (palette.isClassic) 10.dp else 16.dp),
        color = palette.surface,
        border = if (palette.isClassic) BorderStroke(0.6.dp, palette.outlineVariant) else null,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    room.roomName,
                    fontSize = 14.5.sp,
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
                    fontSize = 11.sp,
                    style = TabularNumberStyle,
                    color = palette.textSecondary,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(7.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                units.forEachIndexed { idx, occupied ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(23.dp)
                            .clip(RoundedCornerShape(if (palette.isClassic) 4.dp else 6.dp))
                            .background(if (occupied) colors.occupiedBg else colors.freeBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "${idx + 1}",
                            fontSize = 10.sp,
                            fontWeight = if (occupied) FontWeight.Normal else FontWeight.Bold,
                            style = TabularNumberStyle,
                            color = if (occupied) colors.occupiedText else colors.freeText,
                        )
                    }
                }
            }
        }
    }
}
