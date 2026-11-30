package com.example.mdeps_application

import com.example.mdeps_application.pm.data.remote.UpdateProfileRequestDto
import com.example.mdeps_application.pto.data.remote.CollaborationTaskDto
import com.example.mdeps_application.pto.data.remote.ProjectDto
import com.example.mdeps_application.pto.data.toEntity
import com.example.mdeps_application.pto.data.toRemoteDto
import com.example.mdeps_application.pto.data.normalizedProjectName
import com.example.mdeps_application.pto.domain.Task
import com.example.mdeps_application.pto.data.remote.CollaborationTaskApiService
import com.example.mdeps_application.pto.data.remote.ProjectApiService
import com.example.mdeps_application.pm.data.remote.UserSettingsDto
import com.example.mdeps_application.gro.data.toRemoteDto
import com.example.mdeps_application.gro.domain.Risk
import com.example.mdeps_application.gro.domain.RiskSeverity
import com.example.mdeps_application.gro.domain.RiskStatus
import com.google.gson.GsonBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.http.DELETE
import retrofit2.http.GET

class RemoteContractMappingTest {
    private val gson = GsonBuilder().serializeNulls().create()

    @Test
    fun projectDto_usesBackendFieldNames() {
        val json = gson.toJson(ProjectDto(id = 7, name = "Cloud", userId = 9))

        assertTrue(json.contains("\"userId\":9"))
        assertTrue(json.contains("\"teamMembers\":[]"))
        assertTrue(json.contains("\"milestones\":[]"))
    }

    @Test
    fun collaborationTask_preservesLocalEvidenceWhenCached() {
        val entity = CollaborationTaskDto(id = 22, project = "Cloud", title = "Review")
            .toEntity(projectId = 7, evidenceUri = "file:///evidence.jpg")

        assertEquals(22L, entity.id)
        assertEquals(7L, entity.project_id)
        assertEquals("file:///evidence.jpg", entity.evidence_photo_uri)
    }

    @Test
    fun profilePatch_serializesNullDateOfBirthExplicitly() {
        val request = UpdateProfileRequestDto(
            name = "Alex",
            role = "Project Leader",
            email = "alex@example.com",
            department = "PMO",
            bio = "",
            certifications = emptyList(),
            location = "Lima",
            dateOfBirth = null,
        )

        assertTrue(gson.toJson(request).contains("\"dateOfBirth\":null"))
    }

    @Test
    fun collaborationTask_usesTypedTitleAndCurrentProjectName() {
        val dto = Task(
            id = 0,
            projectId = 41,
            title = "  Validar entregable real  ",
            isCompleted = false,
            evidencePhotoUri = null,
            projectName = "Nombre obsoleto",
        ).toRemoteDto("Proyecto Railway")

        assertEquals("Validar entregable real", dto.title)
        assertEquals("Proyecto Railway", dto.project)
    }

    @Test
    fun projectNameMatching_ignoresCaseAndAllWhitespace() {
        assertEquals(
            "Proyecto Alpha".normalizedProjectName(),
            "  PROYECTO   alpha \t".normalizedProjectName(),
        )
    }

    @Test
    fun collaborationTaskService_usesDedicatedEndpoints() {
        val get = requireNotNull(
            CollaborationTaskApiService::class.java.declaredMethods.first { it.name == "getTasks" }
                .getAnnotation(GET::class.java),
        )
        val delete = requireNotNull(
            CollaborationTaskApiService::class.java.declaredMethods.first { it.name == "deleteTask" }
                .getAnnotation(DELETE::class.java),
        )
        val deleteProject = requireNotNull(
            ProjectApiService::class.java.declaredMethods.first { it.name == "deleteProject" }
                .getAnnotation(DELETE::class.java),
        )

        assertEquals("api/v1/collaboration-tasks", get.value)
        assertEquals("api/v1/collaboration-tasks/{id}", delete.value)
        assertEquals("api/v1/projects/{id}", deleteProject.value)
    }

    @Test
    fun riskCreation_usesOpenStatusAndCurrentProjectSegment() {
        val dto = Risk(
            id = 0,
            projectId = 12,
            title = "Disponibilidad",
            description = "Caída del servicio",
            severity = RiskSeverity.CRITICAL,
            status = RiskStatus.IDENTIFIED,
        ).toRemoteDto("Migración Cloud")

        assertEquals("Caída del servicio", dto.description)
        assertEquals("Critical", dto.severity)
        assertEquals("Open", dto.status)
        assertEquals("Migración Cloud", dto.segment)
    }

    @Test
    fun userSettingsDto_usesExactBackendKeys() {
        val json = gson.toJson(
            UserSettingsDto(
                userId = 9,
                timeZone = "utc_minus_5",
                methodology = "HYBRID",
                summaryFrequency = "DAILY",
                darkMode = true,
                language = "es",
            ),
        )

        assertTrue(json.contains("\"timeZone\""))
        assertTrue(json.contains("\"summaryFrequency\""))
        assertTrue(json.contains("\"darkMode\":true"))
    }
}
