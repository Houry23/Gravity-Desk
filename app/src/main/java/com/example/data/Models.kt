package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class WorkspaceMode(val label: String, val subtitle: String) {
    REMOTE_CONTROL("Remote Control", "PC / Estación local"),
    REMOTE_AGENT("Remote Agent", "Sandbox en la nube");

    companion object {
        fun fromRaw(raw: String): WorkspaceMode =
            entries.firstOrNull { it.name == raw } ?: REMOTE_CONTROL
    }
}

enum class WorkspaceStatus(val label: String) {
    ACTIVE("Activo"),
    RUNNING("Ejecutando"),
    WAITING_APPROVAL("Aprobación"),
    PAUSED("En pausa");

    companion object {
        fun fromRaw(raw: String): WorkspaceStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class TemplateCategory(val label: String) {
    DEBUG("Debug"),
    REVIEW("Review"),
    UI("UI/UX"),
    DEPLOY("Deploy"),
    GENERAL("General");

    companion object {
        fun fromRaw(raw: String): TemplateCategory =
            entries.firstOrNull { it.name == raw } ?: GENERAL
    }
}

enum class PromptEnhanceMode(val label: String, val hint: String) {
    STRUCTURED_TASK("Tarea estructurada", "Objetivo, alcance, restricciones y verificación"),
    BUG_REPORT("Reporte de bug", "Síntoma, pasos, hipótesis y criterio de corrección"),
    CODE_REVIEW("Revisión de código", "Riesgos, arquitectura, pruebas y seguridad"),
    ARCHITECTURE_PLAN("Plan técnico", "Diseño por fases antes de tocar código");

    companion object {
        fun fromRaw(raw: String): PromptEnhanceMode =
            entries.firstOrNull { it.name == raw } ?: STRUCTURED_TASK
    }
}

@Keep
@IgnoreExtraProperties
data class Workspace(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val machineLabel: String = "",
    val mode: String = WorkspaceMode.REMOTE_CONTROL.name,
    val sessionUrl: String = "",
    val branchOrNotes: String = "",
    val status: String = WorkspaceStatus.ACTIVE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedMode: WorkspaceMode get() = WorkspaceMode.fromRaw(mode)
    val parsedStatus: WorkspaceStatus get() = WorkspaceStatus.fromRaw(status)
    val effectiveUrl: String get() = sessionUrl.ifBlank { DEFAULT_ANTIGRAVITY_URL }
}

@Keep
@IgnoreExtraProperties
data class PromptTemplate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = TemplateCategory.GENERAL.name,
    val slashCommand: String = "",
    val body: String = "",
    val favorite: Boolean = false,
    val usageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategory: TemplateCategory get() = TemplateCategory.fromRaw(category)

    fun buildPromptText(): String {
        val cmd = slashCommand.trim()
        return if (cmd.isNotEmpty() && !body.trimStart().startsWith(cmd)) {
            "$cmd ${body.trim()}"
        } else {
            body.trim()
        }
    }
}

@Keep
@IgnoreExtraProperties
data class PromptHistoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val rawInput: String = "",
    val enhancedPrompt: String = "",
    val enhanceMode: String = PromptEnhanceMode.STRUCTURED_TASK.name,
    val workspaceName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val parsedMode: PromptEnhanceMode get() = PromptEnhanceMode.fromRaw(enhanceMode)
}

@Keep
@IgnoreExtraProperties
data class AgentReminder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val workspaceName: String = "",
    val sessionUrl: String = "",
    val durationMinutes: Long = 15L,
    val targetEpochMillis: Long = 0L,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val effectiveUrl: String get() = sessionUrl.ifBlank { DEFAULT_ANTIGRAVITY_URL }
}

const val DEFAULT_ANTIGRAVITY_URL = "https://antigravity.google"

val QuickSlashCommands = listOf(
    "/plan" to "Proponer plan antes de editar",
    "/browser" to "Probar flujo en navegador",
    "/test" to "Ejecutar pruebas y validar",
    "/review" to "Auditar cambios y riesgos",
    "/fix" to "Diagnosticar y corregir error",
    "/refactor" to "Limpiar módulo sin romper API"
)

data class StarterTemplateSeed(
    val title: String,
    val category: TemplateCategory,
    val slashCommand: String,
    val body: String
)

val StarterTemplatePack = listOf(
    StarterTemplateSeed(
        title = "Plan antes de implementar",
        category = TemplateCategory.GENERAL,
        slashCommand = "/plan",
        body = "Analiza los archivos afectados y preséntame un plan breve por fases con riesgos y archivos a modificar antes de escribir código."
    ),
    StarterTemplateSeed(
        title = "Prueba visual móvil en /browser",
        category = TemplateCategory.UI,
        slashCommand = "/browser",
        body = "Abre la vista local en viewport móvil (390px), verifica que no haya desbordes ni errores en consola y repórtame cualquier fallo visual."
    ),
    StarterTemplateSeed(
        title = "Auditoría rápida de PR",
        category = TemplateCategory.REVIEW,
        slashCommand = "/review",
        body = "Revisa el diff actual priorizando regresiones, condiciones de carrera, manejo de errores y pruebas faltantes. Dame un resumen accionable."
    ),
    StarterTemplateSeed(
        title = "Cazar y reparar fallo de pruebas",
        category = TemplateCategory.DEBUG,
        slashCommand = "/fix",
        body = "Ejecuta la suite de pruebas, identifica la causa raíz del primer fallo (sin ocultar errores) y aplica una corrección mínima verificada."
    ),
    StarterTemplateSeed(
        title = "Checklist pre-despliegue",
        category = TemplateCategory.DEPLOY,
        slashCommand = "/test",
        body = "Ejecuta build de producción y tests, revisa variables de entorno requeridas y confírmame si la rama está lista para publicar."
    )
)
