package com.example.mdeps_application.pto.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface ProjectApiService {
    @GET("api/v1/projects")
    suspend fun getProjects(): List<ProjectDto>

    @POST("api/v1/projects")
    suspend fun createProject(@Body project: ProjectDto): ProjectDto

    @PUT("api/v1/projects/{id}")
    suspend fun updateProject(@Path("id") id: Int, @Body project: ProjectDto): ProjectDto

    @DELETE("api/v1/projects/{id}")
    suspend fun deleteProject(@Path("id") id: Int): Response<Unit>
}

interface CollaborationTaskApiService {
    @GET("api/v1/collaboration-tasks")
    suspend fun getTasks(@Query("project") project: String? = null): List<CollaborationTaskDto>

    @POST("api/v1/collaboration-tasks")
    suspend fun createTask(@Body task: CollaborationTaskDto): CollaborationTaskDto

    @PUT("api/v1/collaboration-tasks/{id}")
    suspend fun updateTask(@Path("id") id: Int, @Body task: CollaborationTaskDto): CollaborationTaskDto

    @DELETE("api/v1/collaboration-tasks/{id}")
    suspend fun deleteTask(@Path("id") id: Int): Response<Unit>
}

data class ProjectDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String = "",
    @SerializedName("category") val category: String = "",
    @SerializedName("description") val description: String = "",
    @SerializedName("progress") val progress: Int = 0,
    @SerializedName("status") val status: String = "",
    @SerializedName("startDate") val startDate: String = "",
    @SerializedName("endDate") val endDate: String = "",
    @SerializedName("dueDate") val dueDate: String = "",
    @SerializedName("manager") val manager: String = "",
    @SerializedName("userId") val userId: Int = 0,
    @SerializedName("teamMembers") val teamMembers: List<TeamMemberDto> = emptyList(),
    @SerializedName("milestones") val milestones: List<ProjectMilestoneDto> = emptyList(),
)

data class TeamMemberDto(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("name") val name: String = "",
    @SerializedName("avatar") val avatar: String = "",
)

data class ProjectMilestoneDto(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("name") val name: String = "",
    @SerializedName("date") val date: String = "",
    @SerializedName("type") val type: String = "",
)

data class CollaborationTaskDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("boardId") val boardId: Int = 0,
    @SerializedName("project") val project: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("description") val description: String = "",
    @SerializedName("assignee") val assignee: String = "",
    @SerializedName("assigneeAvatar") val assigneeAvatar: String = "",
    @SerializedName("assigneeColor") val assigneeColor: String = "",
    @SerializedName("status") val status: String = "",
    @SerializedName("priority") val priority: String = "",
    @SerializedName("priorityColor") val priorityColor: String = "",
    @SerializedName("completed") val completed: Boolean = false,
    @SerializedName("comments") val comments: Int = 0,
    @SerializedName("attachments") val attachments: Int = 0,
    @SerializedName("dueDate") val dueDate: String = "",
    @SerializedName("progress") val progress: Int = 0,
    @SerializedName("department") val department: String = "",
)
