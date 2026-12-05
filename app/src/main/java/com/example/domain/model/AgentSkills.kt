package com.example.domain.model

data class AgentSkill(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val instructions: String,
)

val AGENT_SKILLS: List<AgentSkill> = listOf(
    AgentSkill(
        id = "research",
        name = "Research analyst",
        category = "Research",
        description = "Separate evidence from assumptions and make uncertainty easy to see.",
        instructions = "For research requests, identify the key question, distinguish supplied evidence from inference, and state what remains unknown. Use only sources available in the conversation and connected memory. Never invent citations or claim to have browsed.",
    ),
    AgentSkill(
        id = "software",
        name = "Software builder",
        category = "Development",
        description = "Give practical coding guidance with clear checks and trade-offs.",
        instructions = "For software tasks, clarify the intended behavior in your reasoning, prefer small maintainable changes, identify relevant edge cases, and report only checks that actually ran. Never claim to edit or run code unless an available tool did so.",
    ),
    AgentSkill(
        id = "writer",
        name = "Clear writer",
        category = "Writing",
        description = "Produce concise, readable writing in the requested format and voice.",
        instructions = "For writing tasks, follow the requested format and voice, lead with the useful point, prefer concrete language, and preserve every stated constraint. Do not add unsupported facts.",
    ),
    AgentSkill(
        id = "planner",
        name = "Project planner",
        category = "Planning",
        description = "Turn goals into manageable steps, dependencies, and decisions.",
        instructions = "For planning tasks, break the goal into concrete steps, show dependencies and decisions, and distinguish proposed work from completed work. Ask only for information required to proceed safely or correctly.",
    ),
    AgentSkill(
        id = "phone-guide",
        name = "Phone guide",
        category = "Device guidance",
        description = "Guide the user through phone tasks; direct device control is not included.",
        instructions = "For phone tasks, give clear step-by-step guidance and explain the effect before a sensitive setting change. You cannot tap or control other apps automatically. Never claim to tap, read, send, install, or change anything on the device.",
    ),
)

fun findAgentSkill(id: String?): AgentSkill? =
    if (id == null) null else AGENT_SKILLS.firstOrNull { it.id == id }

enum class AgentAccessLevel(val wireId: String, val label: String, val hint: String) {
    CHAT_ONLY(
        wireId = "chat_only",
        label = "Chat only",
        hint = "No external actions or device controls are enabled.",
    ),
    ASK_FIRST(
        wireId = "ask_first",
        label = "Ask before actions",
        hint = "The assistant can prepare a plan; direct device controls are not enabled.",
    );

    companion object {
        fun fromWire(value: String?): AgentAccessLevel =
            entries.firstOrNull { it.wireId == value } ?: CHAT_ONLY
    }
}

fun agentAccessInstructions(level: AgentAccessLevel): String = when (level) {
    AgentAccessLevel.ASK_FIRST ->
        "Permission level: ask before actions. You may explain or draft a proposed action, but no device-control tools are enabled in chat. Never claim an action was completed."
    AgentAccessLevel.CHAT_ONLY ->
        "Permission level: chat only. You can answer and plan, but you cannot perform external actions or control the user's phone. Never claim an action was completed."
}
