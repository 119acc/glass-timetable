package com.glass.timetable.data

import com.glass.timetable.data.entity.Period

/** Default daily period schedule used on first launch; editable later in settings. */
object SampleData {
    val defaultPeriods: List<Period> = listOf(
        Period(id = 1, index = 1, name = "第1节", startTime = "08:00", endTime = "08:45"),
        Period(id = 2, index = 2, name = "第2节", startTime = "08:55", endTime = "09:40"),
        Period(id = 3, index = 3, name = "第3节", startTime = "10:00", endTime = "10:45"),
        Period(id = 4, index = 4, name = "第4节", startTime = "10:55", endTime = "11:40"),
        Period(id = 5, index = 5, name = "第5节", startTime = "14:00", endTime = "14:45"),
        Period(id = 6, index = 6, name = "第6节", startTime = "14:55", endTime = "15:40"),
        Period(id = 7, index = 7, name = "第7节", startTime = "16:00", endTime = "16:45"),
        Period(id = 8, index = 8, name = "第8节", startTime = "16:55", endTime = "17:40")
    )
}
