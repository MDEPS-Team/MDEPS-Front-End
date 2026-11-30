package com.example.mdeps_application.pto.data

import com.example.mdeps_application.pto.data.local.ProjectDao
import com.example.mdeps_application.gro.data.local.MilestoneDao
import com.example.mdeps_application.pto.data.remote.CollaborationTaskApiService
import com.example.mdeps_application.pto.data.remote.ProjectApiService
import com.example.mdeps_application.pto.domain.Project
import com.example.mdeps_application.pto.domain.ProjectRepository
import com.example.mdeps_application.pto.domain.Task
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class OfflineFirstProjectRepository(
    private val projectDao: ProjectDao,
    private val milestoneDao: MilestoneDao,
    private val projectApi: ProjectApiService,
    private val taskApi: CollaborationTaskApiService,
) : ProjectRepository {

    private val projectSyncMutex = Mutex()
    private val taskSyncMutex = Mutex()

    override fun observeProjects(): Flow<List<Project>> =
        projectDao.observeProjects().map { entities ->
            entities.map { it.toDomain() }
        }.onStart { refreshProjects() }

    override fun observeActiveProjectCount(): Flow<Int> =
        projectDao.observeActiveProjectCount()

    override fun observePendingTaskCount(): Flow<Int> =
        projectDao.observePendingTaskCount()

    override fun observeAllTasks(): Flow<List<Task>> =
        projectDao.observeAllTasks().map { entities ->
            entities.map { it.toDomain() }
        }.onStart { refreshTasks() }

    override fun observeTasksByProjectId(projectId: Long): Flow<List<Task>> =
        projectDao.observeTasksByProjectId(projectId).map { entities ->
            entities.map { it.toDomain() }
        }.onStart {
            val projectName = projectDao.getProjectsOnce().firstOrNull { it.id == projectId }?.name
            refreshTasks(projectName)
        }

    override suspend fun insertProject(project: Project): Long {
        val remote = runCatching {
            cacheRemoteProject(projectApi.createProject(project.toRemoteDto(emptyList())))
        }.getOrNull()
        // Si el backend respondió, cacheRemoteProject ya lo guardó con su id remoto.
        return remote?.id ?: projectDao.insertProject(project.toEntity())
    }

    override suspend fun updateProject(project: Project) {
        val milestones = milestoneDao.getMilestonesByProjectId(project.id)
        val remote = runCatching {
            cacheRemoteProject(projectApi.updateProject(project.id.toInt(), project.toRemoteDto(milestones)))
        }.getOrNull()
        projectDao.upsertProject((remote ?: project).toEntity())
    }

    override suspend fun deleteProject(projectId: Long) {
        runCatching { projectApi.deleteProject(projectId.toInt()) }
        projectDao.deleteTasksByProjectId(projectId)
        projectDao.deleteProjectById(projectId)
    }

    override suspend fun insertTask(task: Task): Long {
        val projectName = projectDao.getProjectsOnce()
            .firstOrNull { it.id == task.projectId }
            ?.name
            .orEmpty()
        val taskWithProject = task.copy(title = task.title.trim(), projectName = projectName)
        val remote = projectName.takeIf { it.isNotBlank() }?.let {
            runCatching { taskApi.createTask(taskWithProject.toRemoteDto(projectName)) }.getOrNull()
        }
        return if (remote == null) {
            projectDao.insertTask(taskWithProject.toEntity())
        } else {
            projectDao.insertTask(remote.toEntity(task.projectId, task.evidencePhotoUri))
        }
    }

    override suspend fun updateTask(task: Task) {
        val projectName = projectDao.getProjectsOnce().firstOrNull { it.id == task.projectId }?.name.orEmpty()
        val remote = runCatching {
            taskApi.updateTask(task.id.toInt(), task.toRemoteDto(projectName))
        }.getOrNull()
        projectDao.insertTask(remote?.toEntity(task.projectId, task.evidencePhotoUri) ?: task.toEntity())
    }

    override suspend fun deleteTask(taskId: Long) {
        runCatching { taskApi.deleteTask(taskId.toInt()) }
        projectDao.deleteTaskById(taskId)
    }

    private suspend fun refreshProjects() = projectSyncMutex.withLock {
        runCatching {
            projectApi.getProjects().forEach { cacheRemoteProject(it) }
        }
    }

    private suspend fun refreshTasks(projectName: String? = null) = taskSyncMutex.withLock {
        refreshProjects()
        runCatching {
            val existingEvidence = projectDao.getAllTasksOnce().associate { it.id to it.evidence_photo_uri }
            val projectsByName = projectDao.getProjectsOnce().associateBy { it.name.normalizedProjectName() }
            taskApi.getTasks(projectName).forEach { dto ->
                val project = projectsByName[dto.project.normalizedProjectName()] ?: return@forEach
                projectDao.insertTask(dto.toEntity(project.id, existingEvidence[dto.id.toLong()]))
            }
        }
    }

    private suspend fun cacheRemoteProject(dto: com.example.mdeps_application.pto.data.remote.ProjectDto): Project {
        val project = dto.toDomainProject()
        projectDao.upsertProject(project.toEntity())
        dto.milestones.forEach { milestone ->
            val reached = milestoneDao.getMilestoneById(milestone.id)?.is_reached ?: false
            milestoneDao.insertMilestone(milestone.toEntity(project.id, reached))
        }
        return project
    }
}
