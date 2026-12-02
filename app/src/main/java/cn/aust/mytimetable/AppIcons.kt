package cn.aust.mytimetable

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Lightweight 24x24 Material vector icons so the app does not bundle the entire
 * `material-icons-extended` dependency (~2,000+ unused icons).
 */
internal object AppIcons {
    private fun materialIcon(
        name: String,
        pathData: String,
        fillType: PathFillType = PathFillType.NonZero,
    ): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).addPath(
            pathData = PathParser().parsePathString(pathData).toNodes(),
            pathFillType = fillType,
            fill = SolidColor(Color.Black),
        ).build()

    val CalendarMonth: ImageVector by lazy {
        materialIcon(
            "CalendarMonth",
            "M19,4h-1V2h-2v2H8V2H6v2H5C3.89,4 3.01,4.9 3.01,6L3,20c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2V6C21,4.9 20.1,4 19,4zM19,20H5V10h14V20zM19,8H5V6h14V8zM9,14H7v-2h2V14zM13,14h-2v-2h2V14zM17,14h-2v-2h2V14zM9,18H7v-2h2V18zM13,18h-2v-2h2V18zM17,18h-2v-2h2V18z",
        )
    }

    val CalendarMonthFilled: ImageVector by lazy {
        materialIcon(
            "CalendarMonthFilled",
            "M19,4h-1V2h-2v2H8V2H6v2H5C3.89,4 3.01,4.9 3.01,6L3,20c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2V6C21,4.9 20.1,4 19,4zM5,8.2h14v1.4H5V8.2zM7,12h2v2H7V12zM11,12h2v2h-2V12zM15,12h2v2h-2V12zM7,16h2v2H7V16zM11,16h2v2h-2V16zM15,16h2v2h-2V16z",
            fillType = PathFillType.EvenOdd,
        )
    }

    val GradesOutlined: ImageVector by lazy {
        materialIcon(
            "GradesOutlined",
            "M14,2H6C4.9,2 4,2.9 4,4v16c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V8L14,2zM18,20H6V4h7v5h5V20zM8,12h8v2H8V12zM8,16h5v2H8V16z",
        )
    }

    val GradesFilled: ImageVector by lazy {
        materialIcon(
            "GradesFilled",
            "M14,2H6C4.9,2 4.01,2.9 4.01,4L4,20c0,1.1 0.89,2 1.99,2H18c1.1,0 2,-0.9 2,-2V8L14,2zM16,18H8v-2h8V18zM16,14H8v-2h8V14zM13,9V3.5L18.5,9H13z",
        )
    }

    val RoomOutlined: ImageVector by lazy {
        materialIcon(
            "RoomOutlined",
            "M12,5.69l5,4.5V18h-2v-6H9v6H7v-7.81l5,-4.5M12,3L2,12h3v8h6v-6h2v6h6v-8h3L12,3z",
        )
    }

    val RoomFilled: ImageVector by lazy {
        materialIcon(
            "RoomFilled",
            "M12,3L2.5,11.5h2.5V20c0,0.55 0.45,1 1,1h3.5v-5.5c0,-1.38 1.12,-2.5 2.5,-2.5s2.5,1.12 2.5,2.5V21H18c0.55,0 1,-0.45 1,-1v-8.5h2.5L12,3z",
        )
    }

    val ExamOutlined: ImageVector by lazy {
        materialIcon(
            "ExamOutlined",
            "M11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2zM12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8s8,3.58 8,8S16.42,20 12,20zM12.5,7H11v6l5.25,3.15l0.75,-1.23l-4.5,-2.67V7z",
        )
    }

    val ExamFilled: ImageVector by lazy {
        materialIcon(
            "ExamFilled",
            "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10s10,-4.48 10,-10S17.52,2 12,2zM15.8,15.6L11.2,12.8V7h1.6v5l3.8,2.3L15.8,15.6z",
            fillType = PathFillType.EvenOdd,
        )
    }

    val SecondClassOutlined: ImageVector by lazy {
        materialIcon(
            "SecondClassOutlined",
            "M22,9.24l-7.19,-0.62L12,2L9.19,8.63L2,9.24l5.46,4.73L5.82,21L12,17.27L18.18,21l-1.63,-7.03L22,9.24zM12,15.4l-3.76,2.27l1,-4.28l-3.32,-2.88l4.38,-0.38L12,6.1l1.71,4.04l4.38,0.38l-3.32,2.88l1,4.28L12,15.4z",
        )
    }

    val SecondClassFilled: ImageVector by lazy {
        materialIcon(
            "SecondClassFilled",
            "M12,17.27L18.18,21l-1.64,-7.03L22,9.24l-7.19,-0.61L12,2L9.19,8.63L2,9.24l5.46,4.73L5.82,21L12,17.27z",
        )
    }

    val GridView: ImageVector by lazy {
        materialIcon(
            "GridView",
            "M3,3v8h8V3H3zM9,9H5V5h4V9zM3,13v8h8v-8H3zM9,19H5v-4h4V19zM13,3v8h8V3H13zM19,9h-4V5h4V9zM13,13v8h8v-8H13zM19,19h-4v-4h4V19z",
        )
    }

    val School: ImageVector by lazy {
        materialIcon(
            "School",
            "M12,3L1,9l4,2.18v6L12,21l7,-3.82v-6l2,-1.09V17h2V9L12,3zM18.82,9L12,12.72L5.18,9L12,5.28L18.82,9zM17,15.99l-5,2.73l-5,-2.73v-3.72L12,15l5,-2.73V15.99z",
        )
    }

    val MeetingRoom: ImageVector by lazy {
        materialIcon(
            "MeetingRoom",
            "M19,19V4h-4V3H5v16H3v2h12V6h2v15h4v-2H19zM13,19H7V5h6V19zM10,11h2v2h-2V11z",
        )
    }

    val EventNote: ImageVector by lazy {
        materialIcon(
            "EventNote",
            "M19,3h-1V1h-2v2H8V1H6v2H5C3.9,3 3,3.9 3,5v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V5C21,3.9 20.1,3 19,3zM19,19H5V9h14V19zM19,7H5V5h14V7zM7,11h10v2H7V11zM7,15h7v2H7V15z",
        )
    }

    val QrCodeScanner: ImageVector by lazy {
        materialIcon(
            "QrCodeScanner",
            "M9.5,6.5v3h-3v-3H9.5M11,5H5v6h6V5L11,5zM9.5,14.5v3h-3v-3H9.5M11,13H5v6h6V13L11,13zM17.5,6.5v3h-3v-3H17.5M19,5h-6v6h6V5L19,5zM13,13h1.5v1.5H13V13zM14.5,14.5H16V16h-1.5V14.5zM16,13h1.5v1.5H16V13zM13,16h1.5v1.5H13V16zM14.5,17.5H16V19h-1.5V17.5zM16,16h1.5v1.5H16V16zM17.5,14.5H19V16h-1.5V14.5zM17.5,17.5H19V19h-1.5V17.5zM22,7h-2V4h-3V2h5V7zM22,22v-5h-2v3h-3v2H22zM2,22h5v-2H4v-3H2V22zM2,2v5h2V4h3V2H2z",
        )
    }

    val ArrowBack: ImageVector by lazy {
        materialIcon(
            "ArrowBack",
            "M20,11H7.83l5.59,-5.59L12,4l-8,8l8,8l1.41,-1.41L7.83,13H20V11z",
        )
    }

    val FlashOn: ImageVector by lazy {
        materialIcon(
            "FlashOn",
            "M7,2v11h3v9l7,-12h-4l4,-8H7z",
        )
    }

    val FlashOff: ImageVector by lazy {
        materialIcon(
            "FlashOff",
            "M3.27,3L2,4.27l5,5V13h3v9l3.58,-6.14L17.73,20L19,18.73L3.27,3zM17,10h-4l4,-8H7v2.18l8.46,8.46L17,10z",
        )
    }

    val PhotoLibrary: ImageVector by lazy {
        materialIcon(
            "PhotoLibrary",
            "M22,16V4c0,-1.1 -0.9,-2 -2,-2H8C6.9,2 6,2.9 6,4v12c0,1.1 0.9,2 2,2h12C21.1,18 22,17.1 22,16zM11,12l2.03,2.71L16,11l4,5H8L11,12zM2,6v14c0,1.1 0.9,2 2,2h14v-2H4V6H2z",
        )
    }

    val Add: ImageVector by lazy {
        materialIcon(
            "Add",
            "M19,13h-6v6h-2v-6H5v-2h6V5h2v6h6V13z",
        )
    }

    val Sync: ImageVector by lazy {
        materialIcon(
            "Sync",
            "M12,4V1L8,5l4,4V6c3.31,0 6,2.69 6,6c0,1.01 -0.25,1.97 -0.7,2.8l1.46,1.46C19.54,15.03 20,13.57 20,12C20,7.58 16.42,4 12,4zM12,18c-3.31,0 -6,-2.69 -6,-6c0,-1.01 0.25,-1.97 0.7,-2.8L5.24,7.74C4.46,8.97 4,10.43 4,12c0,4.42 3.58,8 8,8v3l4,-4l-4,-4V18z",
        )
    }

    val Refresh: ImageVector by lazy {
        materialIcon(
            "Refresh",
            "M17.65,6.35C16.2,4.9 14.21,4 12,4c-4.42,0 -7.99,3.58 -7.99,8s3.57,8 7.99,8c3.73,0 6.84,-2.55 7.73,-6h-2.08c-0.82,2.33 -3.04,4 -5.65,4c-3.31,0 -6,-2.69 -6,-6s2.69,-6 6,-6c1.66,0 3.14,0.69 4.22,1.78L13,11h7V4L17.65,6.35z",
        )
    }

    val Settings: ImageVector by lazy {
        materialIcon(
            "Settings",
            "M19.14,12.94c0.04,-0.3 0.06,-0.61 0.06,-0.94c0,-0.32 -0.02,-0.64 -0.07,-0.94l2.03,-1.58c0.18,-0.14 0.23,-0.41 0.12,-0.61l-1.92,-3.32c-0.12,-0.22 -0.37,-0.29 -0.59,-0.22l-2.39,0.96c-0.5,-0.38 -1.03,-0.7 -1.62,-0.94L14.4,2.81c-0.04,-0.24 -0.24,-0.41 -0.48,-0.41h-3.84c-0.24,0 -0.43,0.17 -0.47,0.41L9.25,5.35C8.66,5.59 8.12,5.92 7.63,6.29L5.24,5.33c-0.22,-0.08 -0.47,0 -0.59,0.22L2.74,8.87C2.62,9.08 2.66,9.34 2.86,9.48l2.03,1.58C4.84,11.36 4.8,11.69 4.8,12s0.02,0.64 0.07,0.94l-2.03,1.58c-0.18,0.14 -0.23,0.41 -0.12,0.61l1.92,3.32c0.12,0.22 0.37,0.29 0.59,0.22l2.39,-0.96c0.5,0.38 1.03,0.7 1.62,0.94l0.36,2.54c0.05,0.24 0.24,0.41 0.48,0.41h3.84c0.24,0 0.44,-0.17 0.47,-0.41l0.36,-2.54c0.59,-0.24 1.13,-0.56 1.62,-0.94l2.39,0.96c0.22,0.08 0.47,0 0.59,-0.22l1.92,-3.32c0.12,-0.22 0.07,-0.47 -0.12,-0.61L19.14,12.94zM12,15.6c-1.98,0 -3.6,-1.62 -3.6,-3.6s1.62,-3.6 3.6,-3.6s3.6,1.62 3.6,3.6S13.98,15.6 12,15.6z",
        )
    }

    val Check: ImageVector by lazy {
        materialIcon(
            "Check",
            "M9,16.17L4.83,12l-1.42,1.41L9,19L21,7l-1.41,-1.41L9,16.17z",
        )
    }

    val Search: ImageVector by lazy {
        materialIcon(
            "Search",
            "M15.5,14h-0.79l-0.28,-0.27C15.41,12.59 16,11.11 16,9.5C16,5.91 13.09,3 9.5,3S3,5.91 3,9.5S5.91,16 9.5,16c1.61,0 3.09,-0.59 4.23,-1.57l0.27,0.28v0.79l5,4.99L20.49,19L15.5,14zM9.5,14C7.01,14 5,11.99 5,9.5S7.01,5 9.5,5S14,7.01 14,9.5S11.99,14 9.5,14z",
        )
    }

    val Close: ImageVector by lazy {
        materialIcon(
            "Close",
            "M19,6.41L17.59,5L12,10.59L6.41,5L5,6.41L10.59,12L5,17.59L6.41,19L12,13.41L17.59,19L19,17.59L13.41,12L19,6.41z",
        )
    }

    val ArrowDropDown: ImageVector by lazy {
        materialIcon(
            "ArrowDropDown",
            "M7,10l5,5l5,-5H7z",
        )
    }

    val ChevronLeft: ImageVector by lazy {
        materialIcon(
            "ChevronLeft",
            "M15.41,7.41L14,6l-6,6l6,6l1.41,-1.41L10.83,12L15.41,7.41z",
        )
    }

    val ChevronRight: ImageVector by lazy {
        materialIcon(
            "ChevronRight",
            "M10,6L8.59,7.41L13.17,12l-4.58,4.59L10,18l6,-6L10,6z",
        )
    }

    val LocationOn: ImageVector by lazy {
        materialIcon(
            "LocationOn",
            "M12,2C8.13,2 5,5.13 5,9c0,5.25 7,13 7,13s7,-7.75 7,-13C19,5.13 15.87,2 12,2zM12,11.5c-1.38,0 -2.5,-1.12 -2.5,-2.5s1.12,-2.5 2.5,-2.5s2.5,1.12 2.5,2.5S13.38,11.5 12,11.5z",
        )
    }

    val Schedule: ImageVector by lazy {
        materialIcon(
            "Schedule",
            "M11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2zM12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8s8,3.58 8,8S16.42,20 12,20zM12.5,7H11v6l5.25,3.15l0.75,-1.23l-4.5,-2.67V7z",
        )
    }

    val Person: ImageVector by lazy {
        materialIcon(
            "Person",
            "M12,12c2.21,0 4,-1.79 4,-4s-1.79,-4 -4,-4s-4,1.79 -4,4S9.79,12 12,12zM12,14c-2.67,0 -8,1.34 -8,4v2h16v-2C20,15.34 14.67,14 12,14z",
        )
    }

    val Notes: ImageVector by lazy {
        materialIcon(
            "Notes",
            "M3,18h12v-2H3V18zM3,6v2h18V6H3zM3,13h18v-2H3V13z",
        )
    }

    val Info: ImageVector by lazy {
        materialIcon(
            "Info",
            "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10s10,-4.48 10,-10S17.52,2 12,2zM13,17h-2v-6h2V17zM13,9h-2V7h2V9z",
        )
    }

    val Edit: ImageVector by lazy {
        materialIcon(
            "Edit",
            "M3,17.25V21h3.75L17.81,9.94l-3.75,-3.75L3,17.25zM20.71,7.04c0.39,-0.39 0.39,-1.02 0,-1.41l-2.34,-2.34c-0.39,-0.39 -1.02,-0.39 -1.41,0l-1.83,1.83l3.75,3.75L20.71,7.04z",
        )
    }

    val Delete: ImageVector by lazy {
        materialIcon(
            "Delete",
            "M6,19c0,1.1 0.9,2 2,2h8c1.1,0 2,-0.9 2,-2V7H6V19zM19,4h-3.5l-1,-1h-5l-1,1H5v2h14V4z",
        )
    }
}
