package com.example.mdeps_application.gro.data

import com.example.mdeps_application.gro.data.local.RiskEntity
import com.example.mdeps_application.gro.data.remote.RiskDto
import com.example.mdeps_application.gro.domain.Risk
import com.example.mdeps_application.gro.domain.RiskSeverity
import com.example.mdeps_application.gro.domain.RiskStatus

internal fun Risk.toRemoteDto(segment: String): RiskDto = RiskDto(
    id = id.toInt(),
    description = description.ifBlank { title },
    severity = severity.name.lowercase().replaceFirstChar(Char::titlecase),
    status = if (status == RiskStatus.RESOLVED) "Resolved" else "Open",
    segment = segment,
)

internal fun RiskDto.toEntity(projectId: Long, titleFallback: String? = null): RiskEntity = RiskEntity(
    id = id.toLong(),
    project_id = projectId,
    title = titleFallback?.takeIf { it.isNotBlank() } ?: description,
    description = description,
    severity = severity.toSeverity(),
    status = status.toStatus(),
)

private fun String.toSeverity(): RiskSeverity =
    runCatching { RiskSeverity.valueOf(trim().uppercase()) }.getOrDefault(RiskSeverity.HIGH)

private fun String.toStatus(): RiskStatus = when (trim().lowercase()) {
    "resolved", "closed" -> RiskStatus.RESOLVED
    "mitigating", "in progress" -> RiskStatus.MITIGATING
    else -> RiskStatus.IDENTIFIED
}
