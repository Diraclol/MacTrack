package com.dirac.mactrack.data.ai

import org.json.JSONArray
import org.json.JSONObject

// Preserve the whole call (including provider-specific thought signatures) on the follow-up turn.
data class AiToolCall(val json: String) {
    val id: String get() = JSONObject(json).getString("id")
    val name: String get() = JSONObject(json).getJSONObject("function").getString("name")
    val arguments: String get() = JSONObject(json).getJSONObject("function").optString("arguments", "{}")
}

sealed interface AiStreamEvent {
    data class Text(val text: String) : AiStreamEvent
    data class Calls(val calls: List<AiToolCall>) : AiStreamEvent
}

interface AiTurnClient {
    fun streamTurn(baseUrl: String, apiKey: String, model: String, messages: List<ChatMessage>,
        toolsJson: String? = null): kotlinx.coroutines.flow.Flow<AiStreamEvent>
}

interface AssistantToolRunner {
    val definitions: String
    suspend fun execute(call: AiToolCall): String
}

// OpenAI SSE deltas can interleave calls and split names/arguments at arbitrary character boundaries.
internal class ToolCallAccumulator {
    private val calls = sortedMapOf<Int, JSONObject>()
    fun append(deltas: JSONArray) {
        for (i in 0 until deltas.length()) {
            val delta = deltas.getJSONObject(i)
            val id = delta.optString("id")
            val index = when {
                delta.has("index") -> delta.getInt("index")
                id.isNotBlank() -> calls.entries.firstOrNull { it.value.optString("id") == id }?.key
                    ?: (0..3).firstOrNull { it !in calls } ?: error("Too many assistant tool calls.")
                else -> i
            }
            require(index in 0..3) { "Too many assistant tool calls." }
            val target = calls.getOrPut(index) { JSONObject() }
            merge(target, delta)
            require(target.toString().length <= 32_768) { "Assistant tool arguments are too large." }
        }
    }
    private fun merge(target: JSONObject, delta: JSONObject) {
        delta.keys().forEach { key ->
            if (key == "index") return@forEach
            val value = delta.get(key)
            if (value is JSONObject) {
                val child = target.optJSONObject(key) ?: JSONObject().also { target.put(key, it) }
                merge(child, value)
            } else if (key == "arguments" || key == "name") {
                target.put(key, target.optString(key) + value.toString())
            } else target.put(key, value)
        }
    }
    fun finish(): List<AiToolCall> = calls.values.map { raw ->
        require(raw.optString("id").isNotBlank()) { "Assistant returned a tool call without an ID." }
        require(raw.getJSONObject("function").optString("name").isNotBlank()) { "Assistant returned an unnamed tool call." }
        AiToolCall(raw.toString())
    }.also { require(it.map { call -> call.id }.distinct().size == it.size) { "Duplicate assistant tool IDs." } }
}
