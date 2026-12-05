package com.example.data.network

import com.example.domain.model.ProviderApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

data class ResolvedProviderConfig(
    val apiKey: String,
    val baseUrl: String,
    val model: String,
    val api: ProviderApi,
)

data class ChatTurn(
    val role: String,
    val text: String,
    val imageDataUrls: List<String> = emptyList(),
)

class ProviderHttpException(val status: Int, val detail: String) :
    Exception("The model provider responded with $status")

data class ToolSchemaProperty(
    val type: String,
    val description: String,
    val enumValues: List<String>? = null,
)

data class ToolSpec(
    val name: String,
    val description: String,
    val properties: Map<String, ToolSchemaProperty>,
    val required: List<String>,
)

data class ToolTurn(
    val id: String,
    val name: String,
    val args: JsonObject,
)

sealed interface ToolModelReply {
    data class Text(val text: String) : ToolModelReply
    data class Tool(val turn: ToolTurn, val rawAssistantMessage: JsonElement) : ToolModelReply
}

class ToolConversation(
    val api: ProviderApi,
    val system: String,
    val messages: MutableList<JsonElement> = mutableListOf(),
) {
    fun appendUserText(text: String) {
        if (api == ProviderApi.ANTHROPIC) {
            messages.add(
                buildJsonObject {
                    put("role", "user")
                    put(
                        "content",
                        buildJsonArray {
                            add(buildJsonObject {
                                put("type", "text")
                                put("text", text)
                            })
                        },
                    )
                },
            )
        } else {
            messages.add(
                buildJsonObject {
                    put("role", "user")
                    put("content", text)
                },
            )
        }
    }

    fun appendToolResult(reply: ToolModelReply.Tool, resultText: String) {
        if (api == ProviderApi.ANTHROPIC) {
            messages.add(reply.rawAssistantMessage)
            messages.add(
                buildJsonObject {
                    put("role", "user")
                    put(
                        "content",
                        buildJsonArray {
                            add(buildJsonObject {
                                put("type", "tool_result")
                                put("tool_use_id", reply.turn.id)
                                put("content", resultText)
                            })
                        },
                    )
                },
            )
        } else {
            messages.add(reply.rawAssistantMessage)
            messages.add(
                buildJsonObject {
                    put("role", "tool")
                    put("tool_call_id", reply.turn.id)
                    put("content", resultText)
                },
            )
        }
    }
}

/**
 * Talks to OpenAI-compatible endpoints and Anthropic's Messages API for both
 * streaming chat completions and agent tool-decision turns.
 */
class ChatProviderClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build(),
) {
    companion object {
        private const val ANTHROPIC_VERSION = "2023-06-01"
        private const val MAX_TOKENS = 1024
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        private val DATA_URL = Regex("""^data:(image/[a-z0-9.+-]+);base64,([a-z0-9+/=\s]+)$""", RegexOption.IGNORE_CASE)

        const val BASE_SYSTEM_PROMPT =
            "You are OmniVault, a personal AI assistant. Answer in the language the user writes in. " +
                "Be direct and specific. When an image or a file is attached, read it and answer from its contents; " +
                "if something is unreadable, say which part and ask for it again rather than guessing. " +
                "Saved memory files appear below when the user has connected any: use them as reference and name the file you used. " +
                "You cannot browse the internet or open files outside the conversation and that memory; say so plainly instead of pretending."
    }

    private val json = Json { ignoreUnknownKeys = true }

    fun buildSystemPrompt(
        memory: String = "",
        projectInstructions: String = "",
        skillInstructions: String = "",
        accessInstructions: String = "",
    ): String {
        val sections = mutableListOf(BASE_SYSTEM_PROMPT)
        if (projectInstructions.isNotBlank()) sections.add("Project instructions:\n\n${projectInstructions.trim()}")
        if (skillInstructions.isNotBlank()) sections.add("Installed skill instructions:\n\n${skillInstructions.trim()}")
        if (accessInstructions.isNotBlank()) sections.add("Agent access level:\n\n${accessInstructions.trim()}")
        if (memory.isNotBlank()) sections.add("Saved memory from the user's storage:\n\n${memory.trim()}")
        return sections.joinToString("\n\n")
    }

    fun streamChat(
        config: ResolvedProviderConfig,
        systemPrompt: String,
        turns: List<ChatTurn>,
    ): Flow<String> = flow {
        val baseUrl = config.baseUrl.trimEnd('/')
        val request = if (config.api == ProviderApi.ANTHROPIC) {
            buildAnthropicStreamRequest(config, baseUrl, systemPrompt, turns)
        } else {
            buildOpenAiStreamRequest(config, baseUrl, systemPrompt, turns)
        }

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val detail = response.body?.string()?.take(500).orEmpty()
                throw ProviderHttpException(response.code, detail)
            }
            val body = response.body ?: throw ProviderHttpException(502, "No response stream.")
            val reader = BufferedReader(InputStreamReader(body.byteStream(), Charsets.UTF_8))
            val dataLines = mutableListOf<String>()

            while (true) {
                val line = reader.readLine()
                if (line == null) {
                    if (dataLines.isNotEmpty()) {
                        val payload = dataLines.joinToString("")
                        dataLines.clear()
                        val delta = if (config.api == ProviderApi.ANTHROPIC) {
                            parseAnthropicDelta(payload)
                        } else {
                            parseOpenAiDelta(payload)
                        }
                        if (!delta.isNullOrEmpty()) emit(delta)
                    }
                    break
                }
                if (line.isBlank()) {
                    if (dataLines.isNotEmpty()) {
                        val payload = dataLines.joinToString("")
                        dataLines.clear()
                        val delta = if (config.api == ProviderApi.ANTHROPIC) {
                            parseAnthropicDelta(payload)
                        } else {
                            parseOpenAiDelta(payload)
                        }
                        if (delta == null) break
                        if (delta.isNotEmpty()) emit(delta)
                    }
                } else if (line.startsWith("data:")) {
                    dataLines.add(line.removePrefix("data:").trim())
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    private fun buildOpenAiStreamRequest(
        config: ResolvedProviderConfig,
        baseUrl: String,
        systemPrompt: String,
        turns: List<ChatTurn>,
    ): Request {
        val messagesJson = buildJsonArray {
            add(buildJsonObject {
                put("role", "system")
                put("content", systemPrompt)
            })
            for (turn in turns.takeLast(20)) {
                if (turn.role == "assistant" || turn.imageDataUrls.isEmpty()) {
                    add(buildJsonObject {
                        put("role", turn.role)
                        put("content", turn.text)
                    })
                } else {
                    add(buildJsonObject {
                        put("role", turn.role)
                        put(
                            "content",
                            buildJsonArray {
                                if (turn.text.isNotEmpty()) {
                                    add(buildJsonObject {
                                        put("type", "text")
                                        put("text", turn.text)
                                    })
                                }
                                for (url in turn.imageDataUrls) {
                                    add(buildJsonObject {
                                        put("type", "image_url")
                                        put("image_url", buildJsonObject { put("url", url) })
                                    })
                                }
                            },
                        )
                    })
                }
            }
        }

        val bodyJson = buildJsonObject {
            put("model", config.model)
            put("messages", messagesJson)
            put("stream", true)
            put("max_tokens", MAX_TOKENS)
        }.toString()

        return Request.Builder()
            .url("$baseUrl/chat/completions")
            .post(bodyJson.toRequestBody(JSON_MEDIA))
            .header("Authorization", "Bearer ${config.apiKey}")
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream")
            .build()
    }

    private fun normalizeAnthropicTurns(turns: List<ChatTurn>): List<ChatTurn> {
        val merged = mutableListOf<ChatTurn>()
        for (turn in turns.takeLast(20)) {
            if (turn.text.isBlank() && turn.imageDataUrls.isEmpty()) continue
            if (merged.isEmpty() && turn.role != "user") continue
            val last = merged.lastOrNull()
            if (last != null && last.role == turn.role) {
                val combinedText = listOf(last.text, turn.text).filter { it.isNotBlank() }.joinToString("\n\n")
                merged[merged.lastIndex] = last.copy(
                    text = combinedText,
                    imageDataUrls = last.imageDataUrls + turn.imageDataUrls,
                )
            } else {
                merged.add(turn)
            }
        }
        return merged
    }

    private fun buildAnthropicStreamRequest(
        config: ResolvedProviderConfig,
        baseUrl: String,
        systemPrompt: String,
        turns: List<ChatTurn>,
    ): Request {
        val normalizedTurns = normalizeAnthropicTurns(turns)
        val messagesJson = buildJsonArray {
            for (turn in normalizedTurns) {
                if (turn.imageDataUrls.isEmpty()) {
                    if (turn.text.isNotBlank()) {
                        add(buildJsonObject {
                            put("role", turn.role)
                            put("content", turn.text)
                        })
                    }
                } else {
                    val blocks = mutableListOf<JsonObject>()
                    if (turn.text.isNotBlank()) {
                        blocks.add(buildJsonObject {
                            put("type", "text")
                            put("text", turn.text)
                        })
                    } else {
                        blocks.add(buildJsonObject {
                            put("type", "text")
                            put("text", "Read this image.")
                        })
                    }
                    for (url in turn.imageDataUrls) {
                        val match = DATA_URL.find(url)
                        if (match != null) {
                            blocks.add(buildJsonObject {
                                put("type", "image")
                                put(
                                    "source",
                                    buildJsonObject {
                                        put("type", "base64")
                                        put("media_type", match.groupValues[1].lowercase())
                                        put("data", match.groupValues[2].replace(Regex("\\s+"), ""))
                                    },
                                )
                            })
                        }
                    }
                    if (blocks.isNotEmpty()) {
                        add(buildJsonObject {
                            put("role", turn.role)
                            put("content", JsonArray(blocks))
                        })
                    }
                }
            }
        }

        val bodyJson = buildJsonObject {
            put("model", config.model)
            put("max_tokens", MAX_TOKENS)
            put("system", systemPrompt)
            put("messages", messagesJson)
            put("stream", true)
        }.toString()

        return Request.Builder()
            .url("$baseUrl/messages")
            .post(bodyJson.toRequestBody(JSON_MEDIA))
            .header("x-api-key", config.apiKey)
            .header("anthropic-version", ANTHROPIC_VERSION)
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream")
            .build()
    }

    private fun parseOpenAiDelta(data: String): String? {
        if (data.isBlank()) return ""
        if (data == "[DONE]") return null
        return runCatching {
            val obj = json.parseToJsonElement(data).jsonObject
            val choices = obj["choices"]?.jsonArray ?: return ""
            val first = choices.firstOrNull()?.jsonObject ?: return ""
            val delta = first["delta"]?.jsonObject ?: return ""
            val content = delta["content"] as? JsonPrimitive ?: return ""
            if (content.isString) content.content else ""
        }.getOrDefault("")
    }

    private fun parseAnthropicDelta(data: String): String? {
        if (data.isBlank()) return ""
        if (data == "[DONE]") return null
        return runCatching {
            val obj = json.parseToJsonElement(data).jsonObject
            val type = (obj["type"] as? JsonPrimitive)?.content
            if (type == "message_stop" || type == "error") return null
            val delta = obj["delta"]?.jsonObject ?: return ""
            val deltaType = (delta["type"] as? JsonPrimitive)?.content
            if (deltaType == "text_delta") {
                (delta["text"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: ""
            } else {
                ""
            }
        }.getOrDefault("")
    }

    suspend fun requestToolDecision(
        conversation: ToolConversation,
        tools: List<ToolSpec>,
        config: ResolvedProviderConfig,
    ): ToolModelReply = withContext(Dispatchers.IO) {
        if (conversation.api == ProviderApi.ANTHROPIC) {
            requestAnthropicTool(conversation, tools, config)
        } else {
            requestOpenAiTool(conversation, tools, config)
        }
    }

    private fun parametersJson(spec: ToolSpec): JsonObject = buildJsonObject {
        put("type", "object")
        put(
            "properties",
            buildJsonObject {
                for ((key, prop) in spec.properties) {
                    put(
                        key,
                        buildJsonObject {
                            put("type", prop.type)
                            put("description", prop.description)
                            if (prop.enumValues != null) {
                                put("enum", JsonArray(prop.enumValues.map { JsonPrimitive(it) }))
                            }
                        },
                    )
                }
            },
        )
        put("required", JsonArray(spec.required.map { JsonPrimitive(it) }))
        put("additionalProperties", false)
    }

    private fun requestOpenAiTool(
        conversation: ToolConversation,
        tools: List<ToolSpec>,
        config: ResolvedProviderConfig,
    ): ToolModelReply {
        val baseUrl = config.baseUrl.trimEnd('/')
        val allMessages = buildJsonArray {
            add(buildJsonObject {
                put("role", "system")
                put("content", conversation.system)
            })
            conversation.messages.forEach { add(it) }
        }
        val toolSchemas = buildJsonArray {
            for (tool in tools) {
                add(buildJsonObject {
                    put("type", "function")
                    put(
                        "function",
                        buildJsonObject {
                            put("name", tool.name)
                            put("description", tool.description)
                            put("parameters", parametersJson(tool))
                        },
                    )
                })
            }
        }
        val bodyJson = buildJsonObject {
            put("model", config.model)
            put("stream", false)
            put("max_tokens", MAX_TOKENS)
            put("messages", allMessages)
            if (tools.isNotEmpty()) {
                put("tools", toolSchemas)
                put("tool_choice", "auto")
            }
        }.toString()

        val request = Request.Builder()
            .url("$baseUrl/chat/completions")
            .post(bodyJson.toRequestBody(JSON_MEDIA))
            .header("Authorization", "Bearer ${config.apiKey}")
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .build()

        client.newCall(request).execute().use { res ->
            if (!res.isSuccessful) {
                throw ProviderHttpException(res.code, res.body?.string()?.take(500).orEmpty())
            }
            val body = res.body?.string().orEmpty()
            val payload = json.parseToJsonElement(body).jsonObject
            val message = payload["choices"]?.jsonArray?.firstOrNull()?.jsonObject?.get("message")?.jsonObject
                ?: return ToolModelReply.Text("")

            val toolCalls = message["tool_calls"] as? JsonArray
            val firstCall = toolCalls?.firstOrNull() as? JsonObject
            val fn = firstCall?.get("function") as? JsonObject
            val name = (fn?.get("name") as? JsonPrimitive)?.takeIf { it.isString }?.content
            if (!name.isNullOrBlank()) {
                val id = (firstCall["id"] as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }?.content
                    ?: "call_$name"
                val argsRaw = fn["arguments"]
                val args = parseArgs(argsRaw)
                return ToolModelReply.Tool(ToolTurn(id, name, args), message)
            }

            val text = (message["content"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim().orEmpty()
            return ToolModelReply.Text(text)
        }
    }

    private fun requestAnthropicTool(
        conversation: ToolConversation,
        tools: List<ToolSpec>,
        config: ResolvedProviderConfig,
    ): ToolModelReply {
        val baseUrl = config.baseUrl.trimEnd('/')
        val toolSchemas = buildJsonArray {
            for (tool in tools) {
                add(buildJsonObject {
                    put("name", tool.name)
                    put("description", tool.description)
                    put("input_schema", parametersJson(tool))
                })
            }
        }
        val bodyJson = buildJsonObject {
            put("model", config.model)
            put("max_tokens", MAX_TOKENS)
            put("system", conversation.system)
            put("messages", JsonArray(conversation.messages))
            if (tools.isNotEmpty()) {
                put("tools", toolSchemas)
            }
        }.toString()

        val request = Request.Builder()
            .url("$baseUrl/messages")
            .post(bodyJson.toRequestBody(JSON_MEDIA))
            .header("x-api-key", config.apiKey)
            .header("anthropic-version", ANTHROPIC_VERSION)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .build()

        client.newCall(request).execute().use { res ->
            if (!res.isSuccessful) {
                throw ProviderHttpException(res.code, res.body?.string()?.take(500).orEmpty())
            }
            val body = res.body?.string().orEmpty()
            val payload = json.parseToJsonElement(body).jsonObject
            val blocks = (payload["content"] as? JsonArray) ?: JsonArray(emptyList())
            val toolBlock = blocks.mapNotNull { it as? JsonObject }
                .firstOrNull { (it["type"] as? JsonPrimitive)?.content == "tool_use" }

            if (toolBlock != null) {
                val name = (toolBlock["name"] as? JsonPrimitive)?.content.orEmpty()
                if (name.isNotBlank()) {
                    val id = (toolBlock["id"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
                        ?: "call_$name"
                    val input = (toolBlock["input"] as? JsonObject) ?: JsonObject(emptyMap())
                    val rawAssistant = buildJsonObject {
                        put("role", "assistant")
                        put("content", blocks)
                    }
                    return ToolModelReply.Tool(ToolTurn(id, name, input), rawAssistant)
                }
            }

            val text = blocks.mapNotNull { it as? JsonObject }
                .filter { (it["type"] as? JsonPrimitive)?.content == "text" }
                .mapNotNull { (it["text"] as? JsonPrimitive)?.content }
                .joinToString("")
                .trim()
            return ToolModelReply.Text(text)
        }
    }

    private fun parseArgs(raw: JsonElement?): JsonObject = when (raw) {
        is JsonObject -> raw
        is JsonPrimitive -> if (raw.isString && raw.content.isNotBlank()) {
            runCatching { json.parseToJsonElement(raw.content).jsonObject }.getOrDefault(JsonObject(emptyMap()))
        } else {
            JsonObject(emptyMap())
        }
        else -> JsonObject(emptyMap())
    }
}
