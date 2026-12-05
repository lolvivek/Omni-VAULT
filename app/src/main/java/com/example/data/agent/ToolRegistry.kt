package com.example.data.agent

import com.example.data.local.OmniVaultDatabase
import com.example.data.local.OmniVaultRepository
import com.example.data.network.ToolSchemaProperty
import com.example.data.network.ToolSpec
import com.example.domain.model.MemoryCategory
import com.example.domain.model.MemorySourceType
import com.example.domain.model.PermissionEvaluator
import com.example.domain.model.PermissionLevel
import com.example.domain.model.ToolRisk
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

class ToolArgumentException(override val message: String) : Exception(message)

data class ToolExecutionResult(
    val summary: String,
    val dataJson: String,
)

interface AgentTool {
    val spec: ToolSpec
    val risk: ToolRisk
    suspend fun execute(args: JsonObject): ToolExecutionResult
}

/**
 * Real database-backed agent tools ported from worker/services/tool-registry.ts.
 */
class ToolRegistry(
    private val db: OmniVaultDatabase,
    private val repository: OmniVaultRepository,
) {
    private val tools: List<AgentTool> = listOf(
        object : AgentTool {
            override val risk = ToolRisk.READ
            override val spec = ToolSpec(
                name = "search_memory",
                description = "Search the user's saved memories (preferences, facts, goals, projects) by keyword.",
                properties = mapOf(
                    "query" to ToolSchemaProperty("string", "Keywords to look for in titles and memory text."),
                    "limit" to ToolSchemaProperty("number", "How many memories to return (1-20, default 8)."),
                ),
                required = listOf("query"),
            )

            override suspend fun execute(args: JsonObject): ToolExecutionResult {
                val query = reqString(args, "query", 200)
                val limit = optInt(args, "limit", 1, 20) ?: 8
                val rows = db.memoryDao().getStructuredMemories(200)
                val words = query.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length > 2 }

                val scored = if (words.isEmpty()) {
                    rows.take(limit)
                } else {
                    rows.mapNotNull { row ->
                        val title = row.title.lowercase()
                        val body = row.body.lowercase()
                        var score = 0.0
                        for (w in words) {
                            if (w in title) score += 3.0
                            if (w in body) score += 1.0
                        }
                        if (score > 0) row to (score + row.importance / 10.0) else null
                    }.sortedByDescending { it.second }.take(limit).map { it.first }
                }

                val data = buildJsonObject {
                    put("count", scored.size)
                    put(
                        "matches",
                        buildJsonArray {
                            for (row in scored) {
                                add(buildJsonObject {
                                    put("id", row.id)
                                    put("title", row.title)
                                    put("category", row.category)
                                    put("body", row.body.take(700))
                                })
                            }
                        },
                    )
                }.toString()

                return ToolExecutionResult(
                    summary = if (scored.isNotEmpty()) "Found ${scored.size} memory match(es)." else "No memory matched.",
                    dataJson = data,
                )
            }
        },
        object : AgentTool {
            override val risk = ToolRisk.WRITE
            override val spec = ToolSpec(
                name = "save_memory",
                description = "Save one durable fact about the user (preference, detail, goal, instruction).",
                properties = mapOf(
                    "title" to ToolSchemaProperty("string", "Short label, up to 160 characters."),
                    "body" to ToolSchemaProperty("string", "The fact itself, in one or two sentences."),
                    "category" to ToolSchemaProperty(
                        "string",
                        "Which kind of memory this is.",
                        MemoryCategory.entries.map { it.wireId },
                    ),
                    "importance" to ToolSchemaProperty("number", "1 (low) to 5 (high). Default 3."),
                ),
                required = listOf("title", "body", "category"),
            )

            override suspend fun execute(args: JsonObject): ToolExecutionResult {
                val title = reqString(args, "title", 160)
                val body = reqString(args, "body", 4000)
                val catRaw = reqString(args, "category", 40)
                val category = MemoryCategory.fromWire(catRaw)
                    ?: throw ToolArgumentException("`category` is not one of the allowed memory categories.")
                val importance = optInt(args, "importance", 1, 5) ?: 3

                val saved = repository.addStructuredMemory(
                    category = category,
                    title = title,
                    body = body,
                    importance = importance,
                    source = "tool",
                )
                return ToolExecutionResult(
                    summary = if (saved != null) "Saved a ${category.wireId} memory: \"${saved.title}\"." else "Memory collection is paused or already existed.",
                    dataJson = buildJsonObject {
                        put("saved", saved != null)
                        put("id", saved?.id ?: "")
                    }.toString(),
                )
            }
        },
        object : AgentTool {
            override val risk = ToolRisk.READ
            override val spec = ToolSpec(
                name = "list_projects",
                description = "List the user's project workspaces with a summary of each project's instructions.",
                properties = emptyMap(),
                required = emptyList(),
            )

            override suspend fun execute(args: JsonObject): ToolExecutionResult {
                val rows = db.projectDao().getProjects().take(20)
                val data = buildJsonObject {
                    put(
                        "projects",
                        buildJsonArray {
                            for (row in rows) {
                                add(buildJsonObject {
                                    put("id", row.id)
                                    put("name", row.name)
                                    put("instructions", row.instructions.take(400))
                                })
                            }
                        },
                    )
                }.toString()
                return ToolExecutionResult("Read ${rows.size} project(s).", data)
            }
        },
        object : AgentTool {
            override val risk = ToolRisk.READ
            override val spec = ToolSpec(
                name = "list_tasks",
                description = "List the user's recent agent tasks and their current status.",
                properties = emptyMap(),
                required = emptyList(),
            )

            override suspend fun execute(args: JsonObject): ToolExecutionResult {
                val rows = db.agentTaskDao().getRecentTasks(10)
                val data = buildJsonObject {
                    put(
                        "tasks",
                        buildJsonArray {
                            for (row in rows) {
                                add(buildJsonObject {
                                    put("id", row.id)
                                    put("title", row.title)
                                    put("status", row.status)
                                    put("progress", row.progress)
                                    put("current_step", row.currentStep ?: "")
                                })
                            }
                        },
                    )
                }.toString()
                return ToolExecutionResult("Read ${rows.size} task(s).", data)
            }
        },
        object : AgentTool {
            override val risk = ToolRisk.WRITE
            override val spec = ToolSpec(
                name = "create_task",
                description = "Create a tracked task for multi-step work.",
                properties = mapOf(
                    "title" to ToolSchemaProperty("string", "Short task title."),
                    "objective" to ToolSchemaProperty("string", "What finishing this task means."),
                ),
                required = listOf("title", "objective"),
            )

            override suspend fun execute(args: JsonObject): ToolExecutionResult {
                val title = reqString(args, "title", 160)
                val objective = reqString(args, "objective", 4000)
                val created = repository.createTask(title, objective, PermissionLevel.ASK_EVERY_ACTION)
                return ToolExecutionResult(
                    summary = "Created task \"${created.title}\".",
                    dataJson = buildJsonObject {
                        put("id", created.id)
                        put("title", created.title)
                    }.toString(),
                )
            }
        },
        object : AgentTool {
            override val risk = ToolRisk.WRITE
            override val spec = ToolSpec(
                name = "update_task",
                description = "Record progress on one of the user's tasks.",
                properties = mapOf(
                    "task_id" to ToolSchemaProperty("string", "The task id returned by create_task or list_tasks."),
                    "current_step" to ToolSchemaProperty("string", "What is happening now."),
                    "progress" to ToolSchemaProperty("number", "Percentage complete, 0-100."),
                    "status" to ToolSchemaProperty(
                        "string",
                        "New status.",
                        listOf("running", "paused", "completed", "failed", "cancelled"),
                    ),
                    "result" to ToolSchemaProperty("string", "Final result text when completed."),
                ),
                required = listOf("task_id"),
            )

            override suspend fun execute(args: JsonObject): ToolExecutionResult {
                val taskId = reqString(args, "task_id", 64)
                val existing = db.agentTaskDao().getTask(taskId)
                    ?: return ToolExecutionResult("That task was not found.", """{"updated":false}""")
                val step = optString(args, "current_step", 200) ?: existing.currentStep
                val progress = optInt(args, "progress", 0, 100) ?: existing.progress
                val result = optString(args, "result", 4000) ?: existing.result
                val status = optString(args, "status", 32) ?: existing.status
                if (status !in setOf("running", "paused", "completed", "failed", "cancelled", "queued", "awaiting_approval")) {
                    throw ToolArgumentException("`status` is not a valid task status.")
                }
                val finishedAt = if (status in setOf("completed", "failed", "cancelled")) {
                    System.currentTimeMillis()
                } else {
                    existing.finishedAt
                }
                val updated = existing.copy(
                    currentStep = step,
                    progress = progress,
                    result = result,
                    status = status,
                    updatedAt = System.currentTimeMillis(),
                    finishedAt = finishedAt,
                )
                db.agentTaskDao().updateTask(updated)
                return ToolExecutionResult(
                    summary = "Updated \"${updated.title}\" to $status ($progress%).",
                    dataJson = buildJsonObject {
                        put("updated", true)
                        put("id", updated.id)
                        put("status", updated.status)
                        put("progress", updated.progress)
                    }.toString(),
                )
            }
        },
        object : AgentTool {
            override val risk = ToolRisk.READ
            override val spec = ToolSpec(
                name = "list_storage_files",
                description = "List all files saved in the AI agent's persistent storage.",
                properties = emptyMap(),
                required = emptyList(),
            )

            override suspend fun execute(args: JsonObject): ToolExecutionResult {
                val docs = db.memoryDao().getRecentDocuments(OmniVaultRepository.MAX_STORAGE_FILES)
                val data = buildJsonObject {
                    put("count", docs.size)
                    put(
                        "files",
                        buildJsonArray {
                            for (doc in docs) {
                                add(buildJsonObject {
                                    put("id", doc.id)
                                    put("name", doc.name)
                                    put("source", doc.source)
                                    put("chars", doc.charCount)
                                    put("preview", doc.preview)
                                })
                            }
                        },
                    )
                }.toString()
                return ToolExecutionResult(
                    summary = "Listed ${docs.size} file(s) in agent storage.",
                    dataJson = data,
                )
            }
        },
        object : AgentTool {
            override val risk = ToolRisk.READ
            override val spec = ToolSpec(
                name = "read_storage_file",
                description = "Read the full contents of a file from the AI agent's persistent storage by file id or filename.",
                properties = mapOf(
                    "file" to ToolSchemaProperty("string", "The file id or exact filename from list_storage_files."),
                ),
                required = listOf("file"),
            )

            override suspend fun execute(args: JsonObject): ToolExecutionResult {
                val ref = reqString(args, "file", 160)
                val doc = db.memoryDao().getDocumentById(ref) ?: db.memoryDao().getDocumentByName(ref)
                    ?: return ToolExecutionResult(
                        summary = "No file named \"$ref\" was found in agent storage.",
                        dataJson = buildJsonObject { put("found", false) }.toString(),
                    )
                val content = doc.content.take(12_000)
                val data = buildJsonObject {
                    put("found", true)
                    put("id", doc.id)
                    put("name", doc.name)
                    put("chars", doc.charCount)
                    put("content", content)
                }.toString()
                return ToolExecutionResult(
                    summary = "Read \"${doc.name}\" (${doc.charCount} chars) from agent storage.",
                    dataJson = data,
                )
            }
        },
        object : AgentTool {
            override val risk = ToolRisk.WRITE
            override val spec = ToolSpec(
                name = "write_storage_file",
                description = "Save or update a text, markdown, or JSON file in the AI agent's persistent storage.",
                properties = mapOf(
                    "name" to ToolSchemaProperty("string", "Filename such as summary.md or research-notes.txt."),
                    "content" to ToolSchemaProperty("string", "Text contents to store in agent storage (up to 20,000 chars)."),
                ),
                required = listOf("name", "content"),
            )

            override suspend fun execute(args: JsonObject): ToolExecutionResult {
                val name = reqString(args, "name", 120)
                val content = reqString(args, "content", 20_000)
                val saved = repository.saveLocalStorageFile(
                    name = name,
                    content = content,
                    source = MemorySourceType.AGENT_WRITTEN,
                )
                return ToolExecutionResult(
                    summary = "Saved \"${saved.name}\" (${saved.charCount} chars) to agent storage.",
                    dataJson = buildJsonObject {
                        put("saved", true)
                        put("id", saved.id)
                        put("name", saved.name)
                        put("chars", saved.charCount)
                    }.toString(),
                )
            }
        },
    )

    fun findTool(name: String): AgentTool? = tools.firstOrNull { it.spec.name == name }

    fun callableToolSpecs(level: PermissionLevel): List<ToolSpec> =
        tools.filter { PermissionEvaluator.isToolAllowed(level, it.risk) }.map { it.spec }

    private fun reqString(args: JsonObject, key: String, max: Int): String {
        val primitive = args[key] as? JsonPrimitive
        val text = primitive?.takeIf { it.isString }?.content?.trim().orEmpty()
        if (text.isEmpty()) throw ToolArgumentException("`$key` must be a non-empty string.")
        if (text.length > max) throw ToolArgumentException("`$key` is longer than $max characters.")
        return text
    }

    private fun optString(args: JsonObject, key: String, max: Int): String? {
        val primitive = args[key] as? JsonPrimitive ?: return null
        if (!primitive.isString) return null
        val text = primitive.content.trim()
        if (text.isEmpty()) return null
        if (text.length > max) throw ToolArgumentException("`$key` is longer than $max characters.")
        return text
    }

    private fun optInt(args: JsonObject, key: String, min: Int, max: Int): Int? {
        val primitive = args[key] as? JsonPrimitive ?: return null
        val value = primitive.intOrNull ?: primitive.content.toIntOrNull()
            ?: throw ToolArgumentException("`$key` must be a whole number between $min and $max.")
        if (value < min || value > max) {
            throw ToolArgumentException("`$key` must be a whole number between $min and $max.")
        }
        return value
    }
}
