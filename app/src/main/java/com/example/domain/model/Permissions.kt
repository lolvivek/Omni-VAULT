package com.example.domain.model

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * The permission gate every tool call passes through, ported from
 * worker/security/permissions.ts.
 */
object PermissionEvaluator {

    fun evaluateTool(level: PermissionLevel, risk: ToolRisk): ToolDecision = when {
        level == PermissionLevel.READ_ONLY -> if (risk == ToolRisk.READ) ToolDecision.RUN else ToolDecision.BLOCKED
        risk == ToolRisk.DESTRUCTIVE -> ToolDecision.APPROVE
        level == PermissionLevel.ASK_EVERY_ACTION -> ToolDecision.APPROVE
        else -> ToolDecision.RUN
    }

    fun isToolAllowed(level: PermissionLevel, risk: ToolRisk): Boolean =
        evaluateTool(level, risk) != ToolDecision.BLOCKED

    fun summariseCall(tool: String, args: JsonObject): String {
        if (args.isEmpty()) return "Run $tool"
        val parts = args.entries.take(4).map { (key, value) ->
            val text = formatArgValue(value)
            "$key: $text"
        }
        return "Run $tool — ${parts.joinToString(", ")}"
    }

    private fun formatArgValue(value: JsonElement): String = when (value) {
        is JsonPrimitive -> {
            val content = value.content
            if (value.isString && content.length > 80) "${content.take(80)}…" else content
        }
        is JsonArray -> "${value.size} items"
        is JsonObject -> "object"
    }
}
