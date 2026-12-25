package com.attendx.nova

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AttendXApp() }
    }
}

@Composable
private fun AttendXApp() {
    val context = LocalContext.current
    val store = remember { StudentStore(context) }
    var students by remember { mutableStateOf(store.students()) }
    var name by remember { mutableStateOf("") }
    var rollNumber by remember { mutableStateOf("") }
    var page by remember { mutableStateOf("Students") }
    val today = remember { LocalDate.now().toString() }
    var attendance by remember { mutableStateOf(store.attendance(today)) }
    MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFC7A5FF))) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF1B1032), Color(0xFF080710)))
            ).padding(24.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                Text("AttendX Nova", color = Color.White, fontSize = 32.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Students", "Attendance").forEach { destination ->
                        TextButton(onClick = { page = destination }) { Text(destination, color = if (page == destination) Color.White else Color(0xFFC8B6E8)) }
                    }
                }
                Spacer(Modifier.height(20.dp))
                AnimatedContent(targetState = page, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) }, label = "page") { selected ->
                if (selected == "Students") {
                Column {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Student name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = rollNumber, onValueChange = { rollNumber = it }, label = { Text("Roll number") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(8.dp))
                Button(onClick = { students = store.add(name, rollNumber); name = ""; rollNumber = "" }, enabled = name.isNotBlank()) { Text("Add student") }
                Spacer(Modifier.height(16.dp))
                if (students.isEmpty()) Text("No students added yet", color = Color(0xFFC8B6E8))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(students, key = { it.id }) { student ->
                        Column(Modifier.fillMaxWidth().background(Color(0xFF302443), RoundedCornerShape(16.dp)).padding(16.dp)) {
                            Text(student.name, color = Color.White, fontSize = 18.sp)
                            Text(student.rollNumber, color = Color(0xFFC8B6E8))
                        }
                    }
                }
                }
                } else {
                    Column {
                        Text("Mark Attendance", color = Color.White, fontSize = 24.sp)
                        Text(today, color = Color(0xFFC8B6E8))
                        Text("Marked ${attendance.size} of ${students.size}", color = Color(0xFFC8B6E8), modifier = Modifier.padding(vertical = 12.dp))
                        Row {
                            listOf("Present", "Absent").forEach { status ->
                                TextButton(enabled = students.isNotEmpty(), onClick = { store.markAll(today, students, status); attendance = store.attendance(today) }) { Text("All $status") }
                            }
                        }
                        if (students.isEmpty()) Text("Add students first", color = Color.White)
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(students, key = { it.id }) { student ->
                                Column(Modifier.fillMaxWidth().background(Color(0xFF302443), RoundedCornerShape(16.dp)).padding(12.dp)) {
                                    Text(student.name, color = Color.White, fontSize = 18.sp)
                                    Text(student.rollNumber, color = Color(0xFFC8B6E8))
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        listOf("Present", "Absent", "Leave").forEach { status ->
                                            TextButton(onClick = { store.mark(today, student.id, status); attendance = store.attendance(today) }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                                                Text(if (attendance[student.id] == status) "✓ $status" else status, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                    Row {
                                        listOf("On Duty", "Other").forEach { status ->
                                            TextButton(onClick = { store.mark(today, student.id, status); attendance = store.attendance(today) }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                                                Text(if (attendance[student.id] == status) "✓ $status" else status, fontSize = 12.sp)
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
        }
    }
}
