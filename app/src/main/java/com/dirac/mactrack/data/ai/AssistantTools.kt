package com.dirac.mactrack.data.ai

import com.dirac.mactrack.data.cnf.CnfRepository
import com.dirac.mactrack.data.off.OffLookup
import com.dirac.mactrack.data.off.OpenFoodFactsRepository
import com.dirac.mactrack.data.repository.FoodRepository
import com.dirac.mactrack.data.repository.GoalRepository
import com.dirac.mactrack.data.repository.MealEntryRepository
import com.dirac.mactrack.data.session.LogDateStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

// Read-only, bounded results. Never expose profile fields, complete logs, credentials or write tools.
class AssistantTools(
    private val foods: FoodRepository,
    private val cnf: CnfRepository,
    private val off: OpenFoodFactsRepository,
    private val goals: GoalRepository,
    private val entries: MealEntryRepository,
    private val dates: LogDateStore
) : AssistantToolRunner {
    override val definitions: String = """
        [
          {"type":"function","function":{"name":"search_foods","description":"Search saved foods and the offline Canadian Nutrient File. Results are candidates, not guaranteed exact matches. Nutrients use the stated serving basis.","parameters":{"type":"object","properties":{"query":{"type":"string"}},"required":["query"],"additionalProperties":false}}},
          {"type":"function","function":{"name":"lookup_barcode","description":"Look up a supplied food barcode in Open Food Facts. Do not invent barcodes.","parameters":{"type":"object","properties":{"barcode":{"type":"string"}},"required":["barcode"],"additionalProperties":false}}},
          {"type":"function","function":{"name":"get_daily_context","description":"Read goals, logged totals and remaining macros for the day currently selected in MacTrack. No profile or individual log entries are included.","parameters":{"type":"object","properties":{},"additionalProperties":false}}}
        ]
    """.trimIndent()

    override suspend fun execute(call: AiToolCall): String {
        return try {
            val args = JSONObject(call.arguments)
            val expected = when (call.name) {
                "search_foods" -> setOf("query")
                "lookup_barcode" -> setOf("barcode")
                "get_daily_context" -> emptySet()
                else -> return JSONObject().put("error", "Unknown tool.").toString()
            }
            require(args.keys().asSequence().toSet() == expected)
            when (call.name) {
                "search_foods" -> {
                    val query = args.get("query") as? String ?: error("Invalid query")
                    require(query.trim().length in 2..120)
                    search(query.trim())
                }
                "lookup_barcode" -> {
                    val code = args.get("barcode") as? String ?: error("Invalid barcode")
                    require(code.matches(Regex("[0-9]{8,14}")))
                    when (val result = off.lookup(code)) {
                        OffLookup.NotFound -> JSONObject().put("found", false)
                        // Not "found: false": the product may exist, so the model must not say it doesn't.
                        OffLookup.Unavailable -> JSONObject().put("error", "Lookup unavailable. Do not invent a result.")
                        is OffLookup.Found -> JSONObject().put("found", true).put("source", "open_food_facts")
                            .put("name", result.food.name.take(200)).put("barcode", code)
                            .put("portions", JSONArray().apply {
                                result.food.units.take(6).forEach { unit ->
                                    put(nutrients(unit.per.kcal, unit.per.protein, unit.per.carb, unit.per.fat)
                                        .put("unit", unit.label).put("amount", 1))
                                }
                            })
                    }
                }
                else -> dailyContext()
            }.toString()
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalArgumentException) {
            JSONObject().put("error", "Invalid tool arguments.").toString()
        } catch (e: Exception) {
            JSONObject().put("error", "Lookup unavailable. Do not invent a result.").toString()
        }
    }

    private suspend fun search(query: String): JSONObject = withContext(Dispatchers.IO) {
        val results = JSONArray()
        foods.getAllFoods().first().filter { it.name.contains(query, ignoreCase = true) }.take(5).forEach {
            results.put(nutrients(it.calories, it.proteinG, it.carbG, it.fatG)
                .put("source", "saved").put("id", it.id).put("name", it.name.take(200))
                .put("serving_size", it.servingSize).put("serving_unit", it.servingUnit))
        }
        cnf.search(query, limit = 5).forEach {
            results.put(nutrients(it.kcal, it.protein, it.carb, it.fat)
                .put("source", "cnf").put("id", it.code).put("name", it.name.take(200))
                .put("serving_size", 100).put("serving_unit", "g"))
        }
        JSONObject().put("query", query).put("results", results)
    }

    private suspend fun dailyContext(): JSONObject {
        val date = dates.current()
        val goal = goals.getGoalForDate(date).first()
        val rows = entries.getEntriesForDate(date.toString()).first()
        val calories = rows.sumOf { it.calories }
        val protein = rows.sumOf { it.proteinG }
        val carbs = rows.sumOf { it.carbG }
        val fat = rows.sumOf { it.fatG }
        return JSONObject().put("date", date.toString())
            .put("totals", nutrients(calories, protein, carbs, fat))
            .put("goals", goal?.let { nutrients(it.calorieGoal, it.proteinGoalG, it.carbGoalG, it.fatGoalG) } ?: JSONObject.NULL)
            .put("remaining", goal?.let { nutrients(it.calorieGoal - calories,
                it.proteinGoalG - protein, it.carbGoalG - carbs, it.fatGoalG - fat) } ?: JSONObject.NULL)
    }

    private fun nutrients(calories: Double, protein: Double, carbs: Double, fat: Double): JSONObject =
        JSONObject().put("calories_kcal", calories).put("protein_g", protein)
            .put("carbs_g", carbs).put("fat_g", fat)
}
