package cn.aust.mytimetable.school

import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class CampusEndpointsTest {
    @Test fun parsesGradeReportWithWeakTypesAndSubGrades() {
        val raw = """
            {
              "total_gp": 3.82,
              "total_credits": "42.5",
              "semester_lessons": [
                {
                  "id": 340,
                  "semester_gp": 3.91,
                  "semester_credits": 21,
                  "lessons": [
                    {
                      "id": 1001,
                      "course_name": "工程光学",
                      "course_credit": 4,
                      "course_gp": 4.2,
                      "score_text": "92",
                      "passed": "true",
                      "exam_grades": [
                        {"type": "平时成绩", "score_text": 95, "passed": true},
                        {"type": "期末成绩", "score_text": "90", "passed": 1}
                      ]
                    },
                    {
                      "id": "1002",
                      "course_name": "模拟电子技术",
                      "course_credit": "3.5",
                      "course_gp": "0",
                      "score_text": "56",
                      "passed": "false",
                      "exam_grades": []
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val report = SchoolProtocol.gradeReport(
            JsonParser.parseString(raw),
            mapOf("340" to "2026-2027 学年 · 第 1 学期"),
        )
        assertEquals("3.82", report.totalGp)
        assertEquals("42.5", report.totalCredits)
        assertEquals(1, report.semesters.size)
        val sem = report.semesters[0]
        assertEquals("2026-2027 学年 · 第 1 学期", sem.semesterLabel)
        assertEquals(2, sem.lessons.size)
        assertTrue(sem.lessons[0].passed)
        assertEquals(2, sem.lessons[0].subGrades.size)
        assertEquals("95", sem.lessons[0].subGrades[0].scoreText)
        assertFalse(sem.lessons[1].passed)
    }

    @Test fun parsesCampusBuildingsAndOccupancyMatrix() {
        val buildingsRaw = """
            [
              {
                "id": 1,
                "name": "山南校区",
                "buildings": [
                  {"id": 10, "name": "明理北楼"},
                  {"id": "11", "name": "求是南楼"}
                ]
              }
            ]
        """.trimIndent()
        val campuses = SchoolProtocol.campusBuildings(JsonParser.parseString(buildingsRaw))
        assertEquals(1, campuses.size)
        assertEquals("1", campuses[0].id)
        assertEquals(2, campuses[0].buildings.size)
        assertEquals("明理北楼", campuses[0].buildings[0].name)

        val occRaw = """
            [
              {
                "date": "2026-11-30",
                "max_unit": "12",
                "rooms": [
                  {
                    "room_name": "明理北204",
                    "campus_name": "山南校区",
                    "building_name": "明理北楼",
                    "floor": 2,
                    "room_capacity": 120,
                    "type": "多媒体教室",
                    "occupy_units": ["1", "1", "0", "0", 1, 0, "false", "true"]
                  },
                  {
                    "room_name": "明理南101",
                    "campus_name": "校本部",
                    "building_name": "明理南楼",
                    "floor": "1",
                    "room_capacity": "89",
                    "room_type": "普通教室",
                    "occupy_units": "1100110010"
                  }
                ]
              }
            ]
        """.trimIndent()
        val day = SchoolProtocol.buildingOccupancy(JsonParser.parseString(occRaw))
        assertEquals("2026-11-30", day.date)
        assertEquals(12, day.maxUnit)
        assertEquals(2, day.rooms.size)
        assertEquals(listOf(true, true, false, false, true, false, false, true), day.rooms[0].occupyUnits)
        assertEquals("普通教室", day.rooms[1].roomType)
        assertEquals(listOf(true, true, false, false, true, true, false, false, true, false), day.rooms[1].occupyUnits)
    }

    @Test fun parsesAndSortsExamTasks() {
        val examsRaw = """
            [
              {
                "course_name": "线性代数",
                "date": "2026-12-20",
                "time_start": "14:00",
                "time_end": "16:00",
                "place_name": "明理北301 座号18",
                "exam_type_name": "期末考试",
                "finished": "false"
              },
              {
                "course_name": "大学物理",
                "date": "2026-12-18",
                "time_start": "09:00",
                "time_end": "11:00",
                "place_name": "求是南105 座号06",
                "exam_type_name": "期末考试",
                "finished": false
              }
            ]
        """.trimIndent()
        val tasks = SchoolProtocol.examTasks(JsonParser.parseString(examsRaw))
        assertEquals(2, tasks.size)
        assertEquals("大学物理", tasks[0].courseName)
        assertEquals("线性代数", tasks[1].courseName)
        assertFalse(tasks[0].finished)
        assertFalse(tasks[1].finished)
    }

    @Test fun schoolApiRoutesFourNewCampusEndpointsWithExpectedFields() {
        val calls = mutableListOf<Pair<String, Map<String, String>>>()
        val api = SchoolApi { path, fields, secret ->
            assertEquals("s-secret", secret)
            calls.add(path to fields)
            when (path) {
                "/student/exam/grade/get-grades" -> JsonParser.parseString("""{"total_gp":"3.5","total_credits":"20","semester_lessons":[]}""")
                "/room/borrow/campus/building/search" -> JsonParser.parseString("[]")
                "/room/borrow/occupancy/search" -> JsonParser.parseString("[]")
                "/student/exam/schedule/lesson/get-exam-tasks" -> JsonParser.parseString("[]")
                else -> error("unexpected $path")
            }
        }
        val session = SchoolSession("tok", "s-secret", "0")
        api.examGrades(session, "2")
        api.campusBuildings(session)
        api.buildingOccupancy(session, LocalDate.parse("2026-11-30"), "10")
        api.examTasks(session, "2", "340")

        assertEquals(4, calls.size)
        assertEquals("/student/exam/grade/get-grades", calls[0].first)
        assertEquals("all", calls[0].second["kind"])
        assertEquals("/room/borrow/campus/building/search", calls[1].first)
        assertEquals("false", calls[1].second["authorized"])
        assertEquals("/room/borrow/occupancy/search", calls[2].first)
        assertEquals("2026-11-30", calls[2].second["start_date"])
        assertEquals("10", calls[2].second["building_id"])
        assertEquals("/student/exam/schedule/lesson/get-exam-tasks", calls[3].first)
        assertEquals("340", calls[3].second["semester_id"])
    }
}
