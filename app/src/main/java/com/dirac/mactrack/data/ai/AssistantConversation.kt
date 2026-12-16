package com.dirac.mactrack.data.ai

// At most three tool rounds (four model responses), with up to four calls per round.
// Tool history is scoped to this user turn; follow-up turns can request fresh day context.
class AssistantConversation(private val client: AiTurnClient, private val tools: AssistantToolRunner?) {
    suspend fun reply(baseUrl: String, key: String, model: String, messages: List<ChatMessage>,
        onText: (String) -> Unit, onLookup: () -> Unit): String {
        val history = messages.toMutableList()
        repeat(4) { round ->
            val text = StringBuilder()
            var calls = emptyList<AiToolCall>()
            client.streamTurn(baseUrl, key, model, history.toList(), tools?.definitions).collect { event ->
                when (event) {
                    is AiStreamEvent.Text -> { text.append(event.text); onText(text.toString()) }
                    is AiStreamEvent.Calls -> calls = event.calls
                }
            }
            if (calls.isEmpty()) return text.toString()
            if (tools == null) throw AiException("This chat connection requested unavailable tools.")
            if (round == 3 || calls.size > 4) throw AiException("The assistant reached its lookup limit. Try a simpler question.")
            history += ChatMessage("assistant", text.toString(), toolCalls = calls)
            onLookup()
            calls.forEach { call -> history += ChatMessage("tool", tools.execute(call), toolCallId = call.id) }
        }
        error("Unreachable")
    }
}
