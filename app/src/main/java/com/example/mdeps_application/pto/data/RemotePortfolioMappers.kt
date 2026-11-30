package com.example.mdeps_application.pto.data

import com.example.mdeps_application.gro.data.local.MilestoneEntity
import com.example.mdeps_application.pto.data.local.ProjectEntity
import com.example.mdeps_application.pto.data.local.TaskEntity
import com.example.mdeps_application.pto.data.remote.CollaborationTaskDto
import com.example.mdeps_application.pto.data.remote.ProjectDto
import com.example.mdeps_application.pto.data.remote.ProjectMilestoneDto
import com.example.mdeps_application.pto.data.remote.TeamMemberDto
import com.example.mdeps_application.pto.domain.Project
import com.example.mdeps_application.pto.domain.ProjectStatus
import com.example.mdeps_application.pto.domain.ProjectTeamMember
import com.example.mdeps_application.pto.domain.Task
import com.example.mdeps_application.pto.domain.TaskPriority
import com.example.mdeps_application.pto.domain.TaskStatus
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

internal fun ProjectDto.toDomainProject(): Project = Project(
    id = id.toLong(),
    name = name,
    description = description,
    status = status.toProjectStatus(),
    category = category,
    progress = progress,
    startDate = startDate,
    endDate = endDate,
    dueDate = dueDate,
    manager = manager,
    userId = userId,
    teamMembers = teamMembers.map { ProjectTeamMember(it.id, it.name, it.avatar) },
)

internal fun Project.toRemoteDto(milestones: List<MilestoneEntity>): ProjectDto = ProjectDto(
    id = id.toInt(),
    name = name,
    category = category,
    description = description,
    progress = progress,
    status = status.name,
    startDate = startDate,
    endDate = endDate,
    dueDate = dueDate,
    manager = manager,
    userId = userId,
    teamMembers = teamMembers.map { TeamMemberDto(it.id, it.name, it.avatar) },
    milestones = milestones.map {
        ProjectMilestoneDto(
            id = it.id,
            name = it.title,
            date = it.date_wire.ifBlank { it.target_date.toIsoDate() },
            type = it.type,
        )
    },
)

internal fun ProjectMilestoneDto.toEntity(projectId: Long, reached: Boolean): MilestoneEntity = MilestoneEntity(
    id = id,
    project_id = projectId,
    title = name,
    target_date = date.toEpochMillisOrZero(),
    is_reached = reached,
    type = type,
    date_wire = date,
)

internal fun CollaborationTaskDto.toEntity(projectId: Long, evidenceUri: String?): TaskEntity = TaskEntity(
    id = id.toLong(),
    project_id = projectId,
    title = title,
    is_completed = completed,
    evidence_photo_uri = evidenceUri,
    status = status.toTaskStatus(completed).name,
    priority = priority.toTaskPriority().name,
    due_date = dueDate.toEpochMillisOrNull(),
    assignee = assignee.ifBlank { null },
    story_points = 3,
    description = description.ifBlank { null },
    board_id = boardId,
    project_name = project,
    assignee_avatar = assigneeAvatar,
    assignee_color = assigneeColor,
    priority_color = priorityColor,
    comments = comments,
    attachments = attachments,
    due_date_wire = dueDate,
    progress = progress,
    department = department,
)

internal fun Task.toRemoteDto(currentProjectName: String): CollaborationTaskDto = CollaborationTaskDto(
    id = id.toInt(),
    boardId = boardId,
    project = currentProjectName,
    title = title.trim(),
    description = description.orEmpty(),
    assignee = assignee.orEmpty(),
    assigneeAvatar = assigneeAvatar,
    assigneeColor = assigneeColor,
    status = effectiveStatus.name,
    priority = priority.name,
    priorityColor = priorityColor,
    completed = isCompleted,
    comments = comments,
    attachments = attachments,
    dueDate = dueDateWire.ifBlank { dueDate?.toIsoDate().orEmpty() },
    progress = if (isCompleted) 100 else progress,
    department = department,
)

private fun String.toProjectStatus(): ProjectStatus {
    val normalized = trim().uppercase().replace(' ', '_').replace('-', '_')
    return runCatching { ProjectStatus.valueOf(normalized) }.getOrDefault(ProjectStatus.PLANNING)
}

private fun String.toTaskStatus(completed: Boolean): TaskStatus {
    if (completed) return TaskStatus.DONE
    val normalized = trim().uppercase().replace(' ', '_').replace('-', '_')
    return runCatching { TaskStatus.valueOf(normalized) }.getOrDefault(TaskStatus.TODO)
}

private fun String.toTaskPriority(): TaskPriority =
    runCatching { TaskPriority.valueOf(trim().uppercase()) }.getOrDefault(TaskPriority.P2)

private fun String.toEpochMillisOrNull(): Long? = runCatching { Instant.parse(this).toEpochMilli() }
    .recoverCatching { OffsetDateTime.parse(this).toInstant().toEpochMilli() }
    .recoverCatching { LocalDate.parse(this).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() }
    .recoverCatching {
        LocalDate.parse(this, DateTimeFormatter.ofPattern("dd/MM/yyyy"))
            .atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
    }
    .getOrNull()

private fun String.toEpochMillisOrZero(): Long = toEpochMillisOrNull() ?: 0L

private fun Long.toIsoDate(): String = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate().toString()

internal fun String.normalizedProjectName(): String =
    filterNot(Char::isWhitespace).lowercase()
