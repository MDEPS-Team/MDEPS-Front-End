package com.example.mdeps_application.pto.data

import com.example.mdeps_application.pto.data.local.ProjectEntity
import com.example.mdeps_application.pto.data.local.TaskEntity
import com.example.mdeps_application.pto.domain.Project
import com.example.mdeps_application.pto.domain.ProjectStatus
import com.example.mdeps_application.pto.domain.Task
import com.example.mdeps_application.pto.domain.TaskPriority
import com.example.mdeps_application.pto.domain.TaskStatus
import com.example.mdeps_application.pto.domain.ProjectTeamMember
import com.google.gson.Gson

internal fun ProjectEntity.toDomain(): Project =
    Project(
        id = id,
        name = name,
        description = description,
        status = status.toProjectStatus(),
        category = category,
        progress = progress,
        startDate = start_date,
        endDate = end_date,
        dueDate = due_date,
        manager = manager,
        userId = user_id,
        teamMembers = runCatching {
            Gson().fromJson(team_members_json, Array<ProjectTeamMember>::class.java).toList()
        }.getOrDefault(emptyList()),
    )

internal fun Project.toEntity(): ProjectEntity =
    ProjectEntity(
        id = id,
        name = name,
        description = description,
        status = status.name,
        category = category,
        progress = progress,
        start_date = startDate,
        end_date = endDate,
        due_date = dueDate,
        manager = manager,
        user_id = userId,
        team_members_json = Gson().toJson(teamMembers),
    )

internal fun TaskEntity.toDomain(): Task =
    Task(
        id = id,
        projectId = project_id,
        title = title,
        isCompleted = is_completed,
        evidencePhotoUri = evidence_photo_uri,
        status = status.toTaskStatus(is_completed),
        priority = runCatching { TaskPriority.valueOf(priority) }.getOrDefault(TaskPriority.P2),
        dueDate = due_date,
        assignee = assignee,
        storyPoints = story_points,
        description = description,
        boardId = board_id,
        projectName = project_name,
        assigneeAvatar = assignee_avatar,
        assigneeColor = assignee_color,
        priorityColor = priority_color,
        comments = comments,
        attachments = attachments,
        dueDateWire = due_date_wire,
        progress = progress,
        department = department,
    )

internal fun Task.toEntity(): TaskEntity =
    TaskEntity(
        id = id,
        project_id = projectId,
        title = title,
        is_completed = isCompleted,
        evidence_photo_uri = evidencePhotoUri,
        status = effectiveStatus.name,
        priority = priority.name,
        due_date = dueDate,
        assignee = assignee,
        story_points = storyPoints,
        description = description,
        board_id = boardId,
        project_name = projectName,
        assignee_avatar = assigneeAvatar,
        assignee_color = assigneeColor,
        priority_color = priorityColor,
        comments = comments,
        attachments = attachments,
        due_date_wire = dueDateWire,
        progress = progress,
        department = department,
    )

private fun String.toTaskStatus(isCompleted: Boolean): TaskStatus {
    if (isCompleted) return TaskStatus.DONE
    val parsed = runCatching { TaskStatus.valueOf(this) }.getOrDefault(TaskStatus.TODO)
    return if (parsed == TaskStatus.DONE) TaskStatus.TODO else parsed
}

private fun String.toProjectStatus(): ProjectStatus =
    runCatching { ProjectStatus.valueOf(this) }
        .getOrDefault(ProjectStatus.PLANNING)
