package com.attendx.nova.data

import com.attendx.nova.model.AttendanceSession
import com.attendx.nova.model.AttendanceStatus
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.model.Faculty
import com.attendx.nova.model.Holiday
import com.attendx.nova.model.HolidayType
import com.attendx.nova.model.Period
import com.attendx.nova.model.Student
import java.time.DayOfWeek
import java.time.LocalDate

object AttendXDefaults {

    /** Reference holiday list (Tamil Nadu / India 2026 academic calendar). Editable by the user. */
    fun referenceHolidays2026(): List<Holiday> = listOf(
        Holiday("hol_newyear", "2026-01-01", "New Year's Day", HolidayType.NATIONAL, "Reference holiday — verify campus notice"),
        Holiday("hol_pongal", "2026-01-14", "Pongal", HolidayType.FESTIVAL, "Harvest festival — Tamil Nadu"),
        Holiday("hol_thiruvalluvar", "2026-01-15", "Thiruvalluvar Day", HolidayType.FESTIVAL, "Tamil Nadu state holiday"),
        Holiday("hol_uzhavar", "2026-01-16", "Uzhavar Thirunal", HolidayType.FESTIVAL, "Tamil Nadu state holiday"),
        Holiday("hol_republic", "2026-01-26", "Republic Day", HolidayType.NATIONAL, "National holiday"),
        Holiday("hol_ramzan", "2026-03-21", "Ramzan (Eid-ul-Fitr)", HolidayType.FESTIVAL, "Subject to moon sighting"),
        Holiday("hol_goodfriday", "2026-04-03", "Good Friday", HolidayType.OBSERVANCE, "Observance holiday"),
        Holiday("hol_tamilny", "2026-04-14", "Tamil New Year", HolidayType.FESTIVAL, "Puthandu / Dr. Ambedkar Jayanti"),
        Holiday("hol_mayday", "2026-05-01", "May Day", HolidayType.NATIONAL, "International Workers' Day"),
        Holiday("hol_bakrid", "2026-05-28", "Bakrid (Eid-ul-Adha)", HolidayType.FESTIVAL, "Subject to moon sighting"),
        Holiday("hol_indep", "2026-08-15", "Independence Day", HolidayType.NATIONAL, "National holiday"),
        Holiday("hol_vinayagar", "2026-09-14", "Vinayagar Chaturthi", HolidayType.FESTIVAL, "State festival"),
        Holiday("hol_gandhi", "2026-10-02", "Gandhi Jayanti", HolidayType.NATIONAL, "National holiday"),
        Holiday("hol_ayudha", "2026-10-20", "Ayudha Pooja", HolidayType.FESTIVAL, "State festival"),
        Holiday("hol_vijaya", "2026-10-21", "Vijaya Dashami", HolidayType.FESTIVAL, "State festival"),
        Holiday("hol_diwali", "2026-11-08", "Deepavali", HolidayType.FESTIVAL, "Festival of Lights"),
        Holiday("hol_xmas_eve", "2026-12-24", "Christmas Eve", HolidayType.OBSERVANCE, "Campus observance / optional break"),
        Holiday("hol_xmas", "2026-12-25", "Christmas Day", HolidayType.NATIONAL, "National holiday"),
        Holiday("hol_recess", "2026-12-31", "Year-End Recess", HolidayType.CAMPUS, "Campus year-end break")
    )

    data class SampleDataset(
        val profile: ClassProfile,
        val students: List<Student>,
        val faculty: List<Faculty>,
        val periods: List<Period>,
        val sessions: List<AttendanceSession>
    )

    /** Standard 8-period college schedule (08:40–16:40 with breaks) matching Stitch Step 4 preview. */
    fun defaultEightPeriodTimetable(): List<Period> = buildList {
        for (day in 1..6) {
            add(Period("tpl_${day}_1", day, "P1", "Period 1", "", "", "", 8 * 60 + 40, 9 * 60 + 30))
            add(Period("tpl_${day}_2", day, "P2", "Period 2", "", "", "", 9 * 60 + 30, 10 * 60 + 20))
            add(Period("tpl_${day}_b1", day, "BRK", "Morning Break", "", "", "", 10 * 60 + 20, 10 * 60 + 40, isBreak = true))
            add(Period("tpl_${day}_3", day, "P3", "Period 3", "", "", "", 10 * 60 + 40, 11 * 60 + 30))
            add(Period("tpl_${day}_4", day, "P4", "Period 4", "", "", "", 11 * 60 + 30, 12 * 60 + 20))
            add(Period("tpl_${day}_b2", day, "LCH", "Lunch Break", "", "", "", 12 * 60 + 20, 13 * 60 + 10, isBreak = true))
            add(Period("tpl_${day}_5", day, "P5", "Period 5", "", "", "", 13 * 60 + 10, 14 * 60 + 0))
            add(Period("tpl_${day}_6", day, "P6", "Period 6", "", "", "", 14 * 60 + 0, 14 * 60 + 50))
            add(Period("tpl_${day}_b3", day, "BRK", "Afternoon Break", "", "", "", 14 * 60 + 50, 15 * 60 + 0, isBreak = true))
            add(Period("tpl_${day}_7", day, "P7", "Period 7", "", "", "", 15 * 60 + 0, 15 * 60 + 50))
            add(Period("tpl_${day}_8", day, "P8", "Period 8", "", "", "", 15 * 60 + 50, 16 * 60 + 40))
        }
    }

    /** Explicit opt-in sample dataset for demo/preview exploration (never silently injected). */
    fun buildSampleClass(today: LocalDate = LocalDate.now()): SampleDataset {
        val profile = ClassProfile(
            repName = "Boobesh N",
            repEmail = "boobesh.ad25@campus.edu",
            repRoll = "25AD012",
            institution = "Sri Krishna Institute of Tech",
            department = "AI & DS",
            branch = "B.Tech Artificial Intelligence & Data Science",
            semester = "Semester 3",
            year = "2nd Year",
            section = "Section A",
            tutorName = "Dr. Kavitha R",
            phone = "+91 98400 00001"
        )

        val students = listOf(
            Student("stu_01", "ABDUL RAHMAN B", "25AD001", "711725AD001", "+91 98401 00101", "abdul.r@campus.edu", "Male", "Day Scholar", "Sem 3", true),
            Student("stu_02", "AMBARISH S J", "25AD002", "711725AD002", "+91 98401 00102", "ambarish@campus.edu", "Male", "Hosteller", "Sem 3", false),
            Student("stu_03", "ANFIYA SAALIM M", "25AD003", "711725AD003", "+91 98401 00103", "anfiya@campus.edu", "Female", "Day Scholar", "Sem 3", true),
            Student("stu_04", "BHARATH B", "25AD004", "711725AD004", "+91 98401 00104", "bharath@campus.edu", "Male", "Day Scholar", "Sem 3", false),
            Student("stu_05", "KAMLESHWAR S O", "25AD005", "711725AD005", "+91 98401 00105", "kamlesh@campus.edu", "Male", "Hosteller", "Sem 3", false),
            Student("stu_06", "KARTHICK S", "25AD006", "711725AD006", "+91 98401 00106", "karthick@campus.edu", "Male", "Day Scholar", "Sem 3", true),
            Student("stu_07", "MANOJ A", "25AD007", "711725AD007", "+91 98401 00107", "manoj@campus.edu", "Male", "Hosteller", "Sem 3", false),
            Student("stu_08", "PRIYA M", "25AD008", "711725AD008", "+91 98401 00108", "priya.m@campus.edu", "Female", "Day Scholar", "Sem 3", true),
            Student("stu_09", "ROHIT SHARMA K", "25AD009", "711725AD009", "+91 98401 00109", "rohit.k@campus.edu", "Male", "Day Scholar", "Sem 3", false),
            Student("stu_10", "SNEHA V", "25AD010", "711725AD010", "+91 98401 00110", "sneha.v@campus.edu", "Female", "Hosteller", "Sem 3", false),
            Student("stu_11", "VIGNESH BABU M", "25AD011", "711725AD011", "+91 98401 00111", "vignesh@campus.edu", "Male", "Day Scholar", "Sem 3", false),
            Student("stu_12", "DIVYA SREE R", "25AD012", "711725AD012", "+91 98401 00112", "divya.r@campus.edu", "Female", "Day Scholar", "Sem 3", true)
        )

        val faculty = listOf(
            Faculty("fac_01", "Dr. Kavitha R", "Professor & HoD", "AI & DS", "FAC101", "+91 94440 10101", "kavitha.r@campus.edu", listOf("Artificial Intelligence", "Machine Learning Lab"), true, true),
            Faculty("fac_02", "Dr. Ramesh K", "Associate Professor", "CSE", "FAC102", "+91 94440 10102", "ramesh.k@campus.edu", listOf("Operating Systems", "Distributed Systems"), true, true),
            Faculty("fac_03", "Prof. Meena S", "Assistant Professor", "AI & DS", "FAC103", "+91 94440 10103", "meena.s@campus.edu", listOf("Database Systems", "SQL Lab"), true, false),
            Faculty("fac_04", "Prof. Arun V", "Assistant Professor", "CSE", "FAC104", "+91 94440 10104", "arun.v@campus.edu", listOf("Computer Networks", "Cloud Security"), false, false),
            Faculty("fac_05", "Prof. Priya N", "Assistant Professor", "AI & DS", "FAC105", "+91 94440 10105", "priya.n@campus.edu", listOf("Software Engineering"), true, true),
            Faculty("fac_06", "Mr. Suresh T", "Placement Trainer", "Humanities", "FAC106", "+91 94440 10106", "suresh.t@campus.edu", listOf("Aptitude & Placement"), true, false)
        )

        val periods = buildList {
            for (day in 1..6) {
                add(Period("p_${day}_1", day, "P1", "Operating Systems", "CS301", "Dr. Ramesh K", "LH-204", 8 * 60 + 40, 9 * 60 + 30))
                add(Period("p_${day}_2", day, "P2", "Database Systems", "CS302", "Prof. Meena S", "LH-204", 9 * 60 + 30, 10 * 60 + 20))
                add(Period("p_${day}_b1", day, "BRK", "Morning Break", "", "", "", 10 * 60 + 20, 10 * 60 + 35, isBreak = true))
                add(Period("p_${day}_3", day, "P3", "Artificial Intelligence", "AI301", "Dr. Kavitha R", "AI-Lab 1", 10 * 60 + 35, 11 * 60 + 25))
                add(Period("p_${day}_4", day, "P4", "Computer Networks", "CS304", "Prof. Arun V", "LH-204", 11 * 60 + 25, 12 * 60 + 15))
                add(Period("p_${day}_b2", day, "LCH", "Lunch Break", "", "", "", 12 * 60 + 15, 13 * 60 + 15, isBreak = true))
                add(Period("p_${day}_5", day, "P5", "Machine Learning Lab", "AI305", "Dr. Kavitha R", "AI-Lab 2", 13 * 60 + 15, 14 * 60 + 5))
                add(Period("p_${day}_6", day, "P6", "Software Engineering", "CS306", "Prof. Priya N", "LH-204", 14 * 60 + 5, 14 * 60 + 55))
                add(Period("p_${day}_b3", day, "BRK", "Afternoon Break", "", "", "", 14 * 60 + 55, 15 * 60 + 5, isBreak = true))
                add(Period("p_${day}_7", day, "P7", "Aptitude & Placement", "HS302", "Mr. Suresh T", "Seminar Hall", 15 * 60 + 5, 15 * 60 + 55))
            }
        }

        // Deterministic 18-day attendance history so charts/streaks/alerts work immediately
        val sessions = buildList {
            var d = today.minusDays(24)
            var dayIndex = 0
            while (!d.isAfter(today)) {
                if (d.dayOfWeek != DayOfWeek.SUNDAY) {
                    val entries = students.mapIndexed { sIdx, student ->
                        val status = when {
                            student.rollNumber == "25AD003" -> AttendanceStatus.PRESENT // 100%
                            student.rollNumber == "25AD006" && dayIndex % 7 == 2 -> AttendanceStatus.ON_DUTY
                            student.rollNumber == "25AD005" && dayIndex % 3 == 0 -> AttendanceStatus.ABSENT
                            student.rollNumber == "25AD007" && dayIndex % 2 == 0 -> AttendanceStatus.ABSENT
                            student.rollNumber == "25AD009" && dayIndex % 3 == 1 -> AttendanceStatus.ABSENT
                            student.rollNumber == "25AD011" && dayIndex % 4 == 0 -> AttendanceStatus.LEAVE
                            (dayIndex + sIdx) % 13 == 0 -> AttendanceStatus.ABSENT
                            (dayIndex * 3 + sIdx) % 17 == 0 -> AttendanceStatus.ON_DUTY
                            (dayIndex + sIdx * 2) % 23 == 0 -> AttendanceStatus.LEAVE
                            else -> AttendanceStatus.PRESENT
                        }
                        student.id to status
                    }.toMap()
                    val isToday = d == today
                    add(
                        AttendanceSession(
                            dateIso = d.toString(),
                            periodId = "daily",
                            entries = entries,
                            isLocked = !isToday,
                            savedAt = System.currentTimeMillis() - (today.toEpochDay() - d.toEpochDay()) * 86_400_000L
                        )
                    )
                    dayIndex++
                }
                d = d.plusDays(1)
            }
        }

        return SampleDataset(profile, students, faculty, periods, sessions)
    }
}
