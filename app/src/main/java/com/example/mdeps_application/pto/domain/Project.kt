package com.example.mdeps_application.pto.domain

data class Project(
    val id: Long,
    val name: String,
    val description: String,
    val status: ProjectStatus,
    val category: String = "General",
    val progress: Int = 0,
    val startDate: String = "",
    val endDate: String = "",
    val dueDate: String = "",
    val manager: String = "",
    val userId: Int = 0,
    val teamMembers: List<ProjectTeamMember> = emptyList(),
)

data class ProjectTeamMember(
    val id: Long,
    val name: String,
    val avatar: String,
)
