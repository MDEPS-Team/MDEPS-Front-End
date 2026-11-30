package com.example.mdeps_application.pto.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val description: String,
    val status: String,
    val category: String = "General",
    val progress: Int = 0,
    val start_date: String = "",
    val end_date: String = "",
    val due_date: String = "",
    val manager: String = "",
    val user_id: Int = 0,
    val team_members_json: String = "[]",
)
