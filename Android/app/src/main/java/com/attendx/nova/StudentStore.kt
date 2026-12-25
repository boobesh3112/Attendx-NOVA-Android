package com.attendx.nova

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Local student records for the native app. Web data is not imported automatically. */
data class Student(val id: String, val name: String, val rollNumber: String)

class StudentStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("attendx_native", Context.MODE_PRIVATE)

    fun students(): List<Student> {
        val records = try { JSONArray(preferences.getString("students", "[]")) } catch (_: Exception) { JSONArray() }
        return buildList {
            for (index in 0 until records.length()) {
                val item = records.optJSONObject(index) ?: continue
                add(Student(item.optString("id"), item.optString("name"), item.optString("rollNumber")))
            }
        }
    }

    fun add(name: String, rollNumber: String): List<Student> {
        val updated = students() + Student(UUID.randomUUID().toString(), name.trim(), rollNumber.trim())
        val records = JSONArray()
        updated.forEach { records.put(JSONObject().put("id", it.id).put("name", it.name).put("rollNumber", it.rollNumber)) }
        preferences.edit().putString("students", records.toString()).apply()
        return updated
    }

    fun attendance(date: String): Map<String, String> {
        val records = try { JSONObject(preferences.getString("attendance:$date", "{}") ?: "{}") } catch (_: Exception) { JSONObject() }
        return records.keys().asSequence().associateWith { records.optString(it) }
    }

    fun mark(date: String, studentId: String, status: String) {
        val records = JSONObject(attendance(date))
        records.put(studentId, status)
        preferences.edit().putString("attendance:$date", records.toString()).apply()
    }

    fun markAll(date: String, students: List<Student>, status: String) {
        val records = JSONObject(attendance(date))
        students.forEach { records.put(it.id, status) }
        preferences.edit().putString("attendance:$date", records.toString()).apply()
    }
}
