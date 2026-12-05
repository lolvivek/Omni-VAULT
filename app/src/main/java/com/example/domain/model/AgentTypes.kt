package com.example.domain.model

import kotlinx.serialization.Serializable

enum class ThemePreference(val wireId: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromWire(value: String?): ThemePreference =
            entries.firstOrNull { it.wireId == value } ?: SYSTEM
    }
}

enum class MotionPreference(val wireId: String, val label: String) {
    SYSTEM("system", "System"),
    FULL("full", "Full"),
    REDUCED("reduced", "Reduced");

    companion object {
        fun fromWire(value: String?): MotionPreference =
            entries.firstOrNull { it.wireId == value } ?: SYSTEM
    }
}

enum class OrbState(val label: String, val shortText: String) {
    IDLE("Assistant at rest", "Ready"),
    LISTENING("Assistant listening", "Listening"),
    THINKING("Assistant thinking", "Thinking"),
    SPEAKING("Assistant speaking", "Speaking"),
    EXECUTING("Task running", "Working"),
    ERROR("Assistant unavailable", "Unavailable"),
}

enum class PermissionLevel(
    val level: Int,
    val label: String,
    val description: String,
    val stepBudget: Int,
) {
    READ_ONLY(
        level = 0,
        label = "Read only",
        description = "The assistant may read your memory, projects and tasks. It cannot change anything.",
        stepBudget = 4,
    ),
    ASK_EVERY_ACTION(
        level = 1,
        label = "Ask before every action",
        description = "Every tool call waits for your approval before it runs.",
        stepBudget = 4,
    ),
    RUN_APPROVED(
        level = 2,
        label = "Run approved actions",
        description = "Reading and routine changes run on their own. Destructive actions still ask.",
        stepBudget = 8,
    ),
    AUTONOMOUS(
        level = 3,
        label = "Autonomous within limits",
        description = "Multi-step work runs without interruption, up to the step limit. Destructive actions still ask.",
        stepBudget = 12,
    );

    companion object {
        fun fromLevel(value: Int): PermissionLevel =
            entries.firstOrNull { it.level == value } ?: ASK_EVERY_ACTION
    }
}

enum class ToolRisk(val wireId: String) {
    READ("read"),
    WRITE("write"),
    DESTRUCTIVE("destructive"),
}

enum class ToolDecision {
    RUN,
    APPROVE,
    BLOCKED,
}

enum class TaskStatus(val wireId: String, val label: String) {
    QUEUED("queued", "Queued"),
    RUNNING("running", "Running"),
    AWAITING_APPROVAL("awaiting_approval", "Awaiting approval"),
    PAUSED("paused", "Paused"),
    COMPLETED("completed", "Completed"),
    FAILED("failed", "Failed"),
    CANCELLED("cancelled", "Cancelled");

    val isTerminal: Boolean
        get() = this == COMPLETED || this == FAILED || this == CANCELLED

    companion object {
        fun fromWire(value: String): TaskStatus =
            entries.firstOrNull { it.wireId == value } ?: QUEUED
    }
}

enum class TaskEventKind(val wireId: String, val label: String) {
    LOG("log", "log"),
    TOOL("tool", "tool"),
    TOOL_RESULT("tool_result", "tool result"),
    APPROVAL_REQUEST("approval_request", "approval request"),
    APPROVAL_DECISION("approval_decision", "approval decision"),
    STATUS("status", "status"),
    RESULT("result", "result"),
    ERROR("error", "error");

    companion object {
        fun fromWire(value: String): TaskEventKind =
            entries.firstOrNull { it.wireId == value } ?: LOG
    }
}

enum class MemoryCategory(val wireId: String, val label: String) {
    PREFERENCE("preference", "Preference"),
    PERSON("person", "About me"),
    PROJECT("project", "Project"),
    GOAL("goal", "Goal"),
    INSTRUCTION("instruction", "Instruction"),
    WORKFLOW("workflow", "How I work"),
    FACT("fact", "Fact"),
    CONVERSATION("conversation", "Conversation");

    companion object {
        fun fromWire(value: String): MemoryCategory? =
            entries.firstOrNull { it.wireId == value }
    }
}

enum class MemorySourceType(val wireId: String, val label: String) {
    DEVICE_FILE("device_file", "Device file"),
    LOCAL_NOTE("local_note", "Agent file"),
    AGENT_WRITTEN("agent_written", "Created by agent"),
    GOOGLE_DRIVE("google_drive", "Google Drive"),
    DROPBOX("dropbox", "Dropbox");

    companion object {
        fun fromWire(value: String): MemorySourceType =
            entries.firstOrNull { it.wireId == value } ?: GOOGLE_DRIVE
    }
}

enum class NotificationKind(val wireId: String) {
    TASK_COMPLETED("task_completed"),
    TASK_FAILED("task_failed"),
    APPROVAL_REQUIRED("approval_required"),
    CODE_RUN("code_run"),
    FILE_CREATED("file_created"),
    MCP_LOST("mcp_lost"),
    SYSTEM("system");

    companion object {
        fun fromWire(value: String): NotificationKind =
            entries.firstOrNull { it.wireId == value } ?: SYSTEM
    }
}

@Serializable
data class PendingToolCall(
    val tool: String,
    val argsJson: String,
    val risk: String,
    val summary: String,
)

data class KaggleQuota(
    val gpuUsedHours: Double,
    val gpuReservedHours: Double,
    val gpuTotalHours: Double,
    val gpuRemainingHours: Double,
    val refreshAt: String?,
    val fetchedAt: String,
)

data class ChatAttachmentDraft(
    val id: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val localPath: String,
)
