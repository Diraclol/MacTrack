package com.dirac.mactrack.data.ai

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dirac.mactrack.data.AppDatabase
import com.dirac.mactrack.data.cnf.CnfRepository
import com.dirac.mactrack.data.entity.FoodItem
import com.dirac.mactrack.data.entity.Goal
import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.data.off.OpenFoodFactsRepository
import com.dirac.mactrack.data.repository.*
import com.dirac.mactrack.data.session.LogDateStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class AssistantToolsTest {
    private lateinit var db: AppDatabase
    private lateinit var tools: AssistantTools
    private val date = LocalDate.of(2026, 12, 15)
    private val dates = LogDateStore().apply { set(this@AssistantToolsTest.date) }

    @Before fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        tools = AssistantTools(FoodRepository(db.foodItemDao()), CnfRepository(context), OpenFoodFactsRepository(),
            GoalRepository(db.goalDao()), MealEntryRepository(db.mealEntryDao()), dates)
    }
    @After fun cleanup() { db.close() }
    private fun call(name: String, args: String = "{}", id: String = "call_1") = AiToolCall(
        JSONObject().put("id", id).put("type", "function").put("function",
            JSONObject().put("name", name).put("arguments", args)).toString())

    @Test fun dailyContextUsesSelectedDateAndHistoricalGoalWithoutExposingEntries() = runBlocking {
        val midnight = date.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        db.goalDao().upsert(Goal(calorieGoal = 2000.0, proteinGoalG = 100.0, carbGoalG = 250.0,
            fatGoalG = 60.0, createdAt = midnight - 1))
        db.goalDao().upsert(Goal(calorieGoal = 3000.0, proteinGoalG = 200.0, carbGoalG = 350.0,
            fatGoalG = 90.0, createdAt = midnight))
        db.mealEntryDao().insert(MealEntry(date = date.toString(), timeMinutes = 480, foodName = "PRIVATE LOG NAME",
            amount = 1.0, calories = 2200.0, proteinG = 110.0, carbG = 200.0, fatG = 50.0))
        db.mealEntryDao().insert(MealEntry(date = date.plusDays(1).toString(), timeMinutes = 480, foodName = "Other day",
            amount = 1.0, calories = 800.0, proteinG = 40.0, carbG = 80.0, fatG = 20.0))
        val raw = tools.execute(call("get_daily_context"))
        val result = JSONObject(raw)
        assertEquals(date.toString(), result.getString("date"))
        assertEquals(2000.0, result.getJSONObject("goals").getDouble("calories_kcal"), 0.0)
        assertEquals(2200.0, result.getJSONObject("totals").getDouble("calories_kcal"), 0.0)
        assertEquals(-200.0, result.getJSONObject("remaining").getDouble("calories_kcal"), 0.0)
        assertFalse(raw.contains("PRIVATE LOG NAME"))
        assertEquals(2, db.mealEntryDao().getAllOnce().size)
    }

    @Test fun missingGoalIsUnknownAndEmptyDayHasZeroTotals() = runBlocking {
        val result = JSONObject(tools.execute(call("get_daily_context")))
        assertTrue(result.isNull("goals"))
        assertTrue(result.isNull("remaining"))
        assertEquals(0.0, result.getJSONObject("totals").getDouble("calories_kcal"), 0.0)
    }

    @Test fun localSearchStatesServingBasisAndNeverSavesFoods() = runBlocking {
        db.foodItemDao().upsert(FoodItem(id = "saved", name = "Egg bowl", calories = 400.0,
            proteinG = 30.0, carbG = 20.0, fatG = 15.0, servingSize = 2.0, servingUnit = "bowl"))
        val result = JSONObject(tools.execute(call("search_foods", """{"query":"egg"}""")))
        val rows = result.getJSONArray("results")
        assertTrue(rows.length() in 2..10)
        val saved = rows.getJSONObject(0)
        assertEquals("saved", saved.getString("source"))
        assertEquals(2.0, saved.getDouble("serving_size"), 0.0)
        assertEquals(400.0, saved.getDouble("calories_kcal"), 0.0)
        assertEquals(100.0, rows.getJSONObject(1).getDouble("serving_size"), 0.0)
        assertEquals("cnf", rows.getJSONObject(1).getString("source"))
        assertEquals(1, db.foodItemDao().getAllOnce().size)
        assertTrue(db.recipeDao().getAllRecipesOnce().isEmpty())
    }

    @Test fun invalidUnknownAndWriteToolsReturnErrors() = runBlocking {
        for (request in listOf(call("delete_food"), call("search_foods", """{"query":7}"""),
            call("lookup_barcode", """{"barcode":"https://example.com"}"""),
            call("get_daily_context", """{"date":"2020-01-01"}"""),
            call("search_foods", "{broken"))) {
            assertTrue(JSONObject(tools.execute(request)).has("error"))
        }
        assertTrue(db.foodItemDao().getAllOnce().isEmpty())
    }

    @Test fun splitCallsPreserveArgumentsOrderAndProviderMetadata() {
        val accumulator = ToolCallAccumulator()
        accumulator.append(JSONArray()
            .put(JSONObject().put("index", 1).put("id", "b").put("type", "function")
                .put("function", JSONObject().put("name", "get_daily_").put("arguments", "{")))
            .put(JSONObject().put("index", 0).put("id", "a").put("type", "function")
                .put("function", JSONObject().put("name", "search_").put("arguments", "{\"query\":\"eg"))
                .put("extra_content", JSONObject().put("google", JSONObject().put("thought_signature", "opaque-test-signature")))))
        accumulator.append(JSONArray().put(JSONObject().put("index", 0).put("function",
            JSONObject().put("name", "foods").put("arguments", "g\"}")))
            .put(JSONObject().put("index", 1).put("function", JSONObject().put("name", "context").put("arguments", "}"))))
        val calls = accumulator.finish()
        assertEquals(listOf("a", "b"), calls.map { it.id })
        assertEquals("egg", JSONObject(calls[0].arguments).getString("query"))
        assertEquals("get_daily_context", calls[1].name)
        val body = JSONObject(AiClient().requestBody("test", listOf(
            ChatMessage("assistant", "", toolCalls = calls), ChatMessage("tool", "{}", toolCallId = "a")), true, tools.definitions))
        val returned = body.getJSONArray("messages").getJSONObject(0).getJSONArray("tool_calls").getJSONObject(0)
        assertEquals("opaque-test-signature", returned.getJSONObject("extra_content").getJSONObject("google").getString("thought_signature"))
        assertEquals("a", body.getJSONArray("messages").getJSONObject(1).getString("tool_call_id"))
    }

    @Test fun geminiParallelCallsWithoutIndicesRemainSeparate() {
        val accumulator = ToolCallAccumulator()
        accumulator.append(JSONArray().put(JSONObject(call("get_daily_context", id = "one").json))
            .put(JSONObject(call("search_foods", "{\"query\":\"egg\"}", "two").json)))
        assertEquals(listOf("get_daily_context", "search_foods"), accumulator.finish().map { it.name })
        assertEquals("egg", JSONObject(accumulator.finish()[1].arguments).getString("query"))
        val separateChunks = ToolCallAccumulator()
        separateChunks.append(JSONArray().put(JSONObject(call("get_daily_context", id = "one").json)))
        separateChunks.append(JSONArray().put(JSONObject(call("get_daily_context", id = "two").json)))
        assertEquals(listOf("one", "two"), separateChunks.finish().map { it.id })
    }

    @Test fun toolConversationSendsResultsAndReturnsOnlyFinalText() = runBlocking {
        val requests = mutableListOf<List<ChatMessage>>()
        var executed = 0
        val runner = object : AssistantToolRunner {
            override val definitions = tools.definitions
            override suspend fun execute(call: AiToolCall): String { executed++; return "{\"remaining\":700}" }
        }
        val client = object : AiTurnClient {
            override fun streamTurn(baseUrl: String, apiKey: String, model: String,
                messages: List<ChatMessage>, toolsJson: String?): Flow<AiStreamEvent> {
                requests += messages
                return if (requests.size == 1) flowOf(AiStreamEvent.Text("Checking."),
                    AiStreamEvent.Calls(listOf(call("get_daily_context"))))
                else flowOf(AiStreamEvent.Text("700 calories left."))
            }
        }
        val answer = AssistantConversation(client, runner).reply("", "", "", listOf(ChatMessage("user", "What remains?")), {}, {})
        assertEquals("700 calories left.", answer)
        assertEquals(1, executed)
        assertEquals("tool", requests[1].last().role)
        assertEquals("call_1", requests[1].last().toolCallId)
        assertTrue(requests[1].last().content.contains("700"))
    }

    @Test fun loopingModelStopsAfterThreeToolRounds() = runBlocking {
        var executed = 0
        val runner = object : AssistantToolRunner {
            override val definitions = tools.definitions
            override suspend fun execute(call: AiToolCall): String { executed++; return "{}" }
        }
        val client = object : AiTurnClient {
            override fun streamTurn(baseUrl: String, apiKey: String, model: String,
                messages: List<ChatMessage>, toolsJson: String?) = flowOf<AiStreamEvent>(AiStreamEvent.Calls(listOf(call("get_daily_context"))))
        }
        try {
            AssistantConversation(client, runner).reply("", "", "", emptyList(), {}, {})
            fail("Expected lookup limit")
        } catch (expected: AiException) { assertTrue(expected.message!!.contains("limit")) }
        assertEquals(3, executed)
    }

    @Test fun cancellationPropagatesWithoutAnotherModelRequest() = runBlocking {
        var requests = 0
        val client = object : AiTurnClient {
            override fun streamTurn(baseUrl: String, apiKey: String, model: String,
                messages: List<ChatMessage>, toolsJson: String?): Flow<AiStreamEvent> {
                requests++
                return flowOf(AiStreamEvent.Calls(listOf(call("get_daily_context"))))
            }
        }
        val runner = object : AssistantToolRunner {
            override val definitions = tools.definitions
            override suspend fun execute(call: AiToolCall): String = throw CancellationException()
        }
        try {
            AssistantConversation(client, runner).reply("", "", "", emptyList(), {}, {})
            fail("Expected cancellation")
        } catch (expected: CancellationException) { }
        assertEquals(1, requests)
    }
}
