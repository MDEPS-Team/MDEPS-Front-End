package com.example.mdeps_application.gro.data

import com.example.mdeps_application.gro.data.local.RiskDao
import com.example.mdeps_application.gro.data.remote.RiskApiService
import com.example.mdeps_application.gro.domain.Risk
import com.example.mdeps_application.gro.domain.RiskRepository
import com.example.mdeps_application.pto.data.local.ProjectDao
import com.example.mdeps_application.pto.data.normalizedProjectName
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class OfflineFirstRiskRepository(
    private val riskDao: RiskDao,
    private val projectDao: ProjectDao,
    private val api: RiskApiService,
) : RiskRepository {

    private val syncMutex = Mutex()

    override fun observeAllRisks(): Flow<List<Risk>> =
        riskDao.observeAllRisks().map { entities ->
            entities.map { it.toDomain() }
        }.onStart { refreshAllProjects() }

    override fun observeRisksByProjectId(projectId: Long): Flow<List<Risk>> =
        riskDao.observeRisksByProjectId(projectId).map { entities ->
            entities.map { it.toDomain() }
        }.onStart { refreshProject(projectId) }

    override suspend fun insertRisk(risk: Risk): Long {
        val projectName = projectName(risk.projectId)
        val remote = projectName?.let {
            runCatching { api.createRisk(risk.toRemoteDto(it)) }.getOrNull()
        }
        return riskDao.insertRisk(remote?.toEntity(risk.projectId, risk.title) ?: risk.toEntity())
    }

    override suspend fun updateRisk(risk: Risk) {
        val projectName = projectName(risk.projectId)
        val remote = projectName?.let {
            runCatching { api.updateRisk(risk.id.toInt(), risk.toRemoteDto(it)) }.getOrNull()
        }
        riskDao.insertRisk(remote?.toEntity(risk.projectId, risk.title) ?: risk.toEntity())
    }

    override suspend fun deleteRiskById(riskId: Long) {
        runCatching { api.deleteRisk(riskId.toInt()) }
        riskDao.deleteRiskById(riskId)
    }

    override suspend fun deleteRisksForProject(projectId: Long) {
        riskDao.getRisksByProjectId(projectId).forEach { risk ->
            runCatching { api.deleteRisk(risk.id.toInt()) }
        }
        riskDao.deleteRisksByProjectId(projectId)
    }

    private suspend fun refreshAllProjects() = syncMutex.withLock {
        projectDao.getProjectsOnce().forEach { project -> refreshProjectUnlocked(project.id, project.name) }
    }

    private suspend fun refreshProject(projectId: Long) = syncMutex.withLock {
        projectName(projectId)?.let { refreshProjectUnlocked(projectId, it) }
    }

    private suspend fun refreshProjectUnlocked(projectId: Long, projectName: String) {
        runCatching {
            val localTitles = riskDao.getRisksByProjectId(projectId).associate { it.id to it.title }
            api.getRisks(projectName).forEach { dto ->
                if (dto.segment.isBlank() || dto.segment.normalizedProjectName() == projectName.normalizedProjectName()) {
                    riskDao.insertRisk(dto.toEntity(projectId, localTitles[dto.id.toLong()]))
                }
            }
        }
    }

    private suspend fun projectName(projectId: Long): String? =
        projectDao.getProjectsOnce().firstOrNull { it.id == projectId }?.name
}
