package com.example.mdeps_application.gro.data

import com.example.mdeps_application.gro.data.local.MilestoneDao
import com.example.mdeps_application.gro.domain.Milestone
import com.example.mdeps_application.gro.domain.MilestoneRepository
import com.example.mdeps_application.pto.data.local.ProjectDao
import com.example.mdeps_application.pto.data.remote.ProjectApiService
import com.example.mdeps_application.pto.data.toDomain
import com.example.mdeps_application.pto.data.toRemoteDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class OfflineFirstMilestoneRepository(
    private val milestoneDao: MilestoneDao,
    private val projectDao: ProjectDao,
    private val projectApi: ProjectApiService,
) : MilestoneRepository {

    override fun observeAllMilestones(): Flow<List<Milestone>> =
        milestoneDao.observeAllMilestones().map { entities ->
            entities.map { it.toDomain() }
        }

    override fun observeMilestonesByProjectId(projectId: Long): Flow<List<Milestone>> =
        milestoneDao.observeMilestonesByProjectId(projectId).map { entities ->
            entities.map { it.toDomain() }
        }

    override suspend fun insertMilestone(milestone: Milestone): Long {
        val id = milestoneDao.insertMilestone(milestone.toEntity())
        syncParentProject(milestone.projectId)
        return id
    }

    override suspend fun updateMilestone(milestone: Milestone) {
        milestoneDao.updateMilestone(milestone.toEntity())
        syncParentProject(milestone.projectId)
    }

    override suspend fun deleteMilestoneById(milestoneId: Long) {
        val projectId = milestoneDao.getMilestoneById(milestoneId)?.project_id
        milestoneDao.deleteMilestoneById(milestoneId)
        projectId?.let { syncParentProject(it) }
    }

    override suspend fun deleteMilestonesForProject(projectId: Long) {
        milestoneDao.deleteMilestonesByProjectId(projectId)
        syncParentProject(projectId)
    }

    private suspend fun syncParentProject(projectId: Long) {
        val project = projectDao.getProjectsOnce().firstOrNull { it.id == projectId } ?: return
        val milestones = milestoneDao.getMilestonesByProjectId(projectId)
        runCatching {
            projectApi.updateProject(projectId.toInt(), project.toDomain().toRemoteDto(milestones))
        }
    }
}
