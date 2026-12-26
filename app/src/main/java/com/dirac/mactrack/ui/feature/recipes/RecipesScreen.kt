package com.dirac.mactrack.ui.feature.recipes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.dirac.mactrack.ui.common.parseNumber
import com.dirac.mactrack.ui.common.isBadNumber
import com.dirac.mactrack.ui.common.TrackerPanel
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.dirac.mactrack.ui.common.DeleteConfirmation
import com.dirac.mactrack.ui.common.DeleteRequest
import androidx.compose.runtime.LaunchedEffect
import com.dirac.mactrack.ui.common.MissingIngredientRow
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dirac.mactrack.data.food.foodIcon
import com.dirac.mactrack.ui.common.BuilderEmptyState
import com.dirac.mactrack.ui.common.CreateTopBar
import com.dirac.mactrack.ui.common.EditAmountDialog
import com.dirac.mactrack.ui.common.IngredientDisplayRow
import com.dirac.mactrack.ui.common.InlineValueField
import com.dirac.mactrack.ui.common.LabeledFieldRow
import com.dirac.mactrack.ui.common.MacroPills
import com.dirac.mactrack.ui.common.SectionCardHeader
import com.dirac.mactrack.ui.common.SegmentedToggle

private fun amountText(x: Double): String =
    if (x % 1.0 == 0.0) x.toInt().toString() else (kotlin.math.round(x * 100.0) / 100.0).toString()

// Create Recipe: name, how many servings it makes, an optional finished (cooked) weight, and an
// ingredient list. The "+" / "Add ingredient" buttons open the food-search screen in picker mode
// (onAddIngredients). Ingredients show with their amount and macros, above a macro-summary pill row;
// a Per Serving / Recipe Total toggle divides everything by the serving count. Tap a row to change how
// much of that food the recipe uses, or remove it.
@Composable
fun RecipesScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onAddIngredients: () -> Unit = {},
    onSaved: () -> Unit = {}
) {
    val viewModel: RecipesViewModel = viewModel(factory = RecipesViewModel.Factory)
    var pendingDelete by remember { mutableStateOf<DeleteRequest?>(null) }
    pendingDelete?.let { DeleteConfirmation(it) { pendingDelete = null } }
    val foods by viewModel.foods.collectAsState()
    val ingredients by viewModel.ingredients.collectAsState()
    val initial by viewModel.initial.collectAsState()

    var name by rememberSaveable { mutableStateOf("") }
    var makes by rememberSaveable { mutableStateOf("1") }
    var cooked by rememberSaveable { mutableStateOf("") }
    // false = Recipe Total (matches the reference default); true = Per Serving.
    var perServing by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }

    // When editing, seed the fields once from the loaded recipe.
    var seeded by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(initial) {
        val r = initial
        if (r != null && !seeded) {
            name = r.name
            makes = amountText(r.makesServings)
            cooked = r.cookedWeightG?.let { amountText(it) } ?: ""
            seeded = true
        }
    }

    val foodsById = foods.orEmpty().associateBy { it.id }
    val complete = foods != null && ingredients.all { it.foodId in foodsById }
    val makesN = if (makes.isBlank()) 1.0 else parseNumber(makes) ?: 0.0
    val div = if (perServing && makesN > 0.0) makesN else 1.0
    val canSave = complete && name.isNotBlank() && makesN > 0.0 && !isBadNumber(cooked) && ingredients.isNotEmpty()

    Column(modifier = modifier.fillMaxSize()) {
        CreateTopBar(
            title = if (viewModel.isEditing) "Edit Recipe" else "Create Recipe",
            onBack = onBack,
            saveEnabled = canSave,
            onSave = {
                viewModel.saveRecipe(
                    name = name,
                    makesServings = makesN,
                    cookedWeightG = parseNumber(cooked),
                    emoji = initial?.emoji,
                    ingredients = ingredients.map { it.foodId to it.servings },
                    onDone = onSaved
                )
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                TrackerPanel(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        LabeledFieldRow(label = "Name") {
                            InlineValueField(
                                value = name,
                                onValueChange = { name = it },
                                placeholder = "Name",
                                modifier = Modifier.fillMaxWidth(0.6f)
                            )
                        }
                        HorizontalDivider()
                        LabeledFieldRow(label = "Total Servings", subtitle = if (makesN > 0.0) "How many it makes, e.g. 12" else "Enter a number above 0, e.g. 12") {
                            InlineValueField(
                                value = makes,
                                onValueChange = { makes = it },
                                placeholder = "1",
                                numeric = true,
                                modifier = Modifier.width(56.dp)
                            )
                        }
                        HorizontalDivider()
                        LabeledFieldRow(label = "Total Weight After Cooking", subtitle = if (isBadNumber(cooked)) "Enter a number, e.g. 850" else "Optionally add a weight measurement") {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                InlineValueField(
                                    value = cooked,
                                    onValueChange = { cooked = it },
                                    placeholder = "0",
                                    numeric = true,
                                    modifier = Modifier.width(56.dp)
                                )
                                Text(" g", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            item {
                TrackerPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionCardHeader("Ingredients", onAddIngredients)
                        if (ingredients.isEmpty()) {
                            BuilderEmptyState(
                                if (viewModel.isEditing) "Add at least one food to save and log this recipe."
                                else "Add ingredients to start building your recipe",
                                "Add ingredient", onAddIngredients
                            )
                        } else {
                            SegmentedToggle(
                                leftLabel = "Per Serving",
                                rightLabel = "Recipe Total",
                                leftSelected = perServing,
                                onSelectLeft = { perServing = true },
                                onSelectRight = { perServing = false }
                            )
                            val p = ingredients.sumOf { (foodsById[it.foodId]?.proteinG ?: 0.0) * it.servings } / div
                            val c = ingredients.sumOf { (foodsById[it.foodId]?.carbG ?: 0.0) * it.servings } / div
                            val f = ingredients.sumOf { (foodsById[it.foodId]?.fatG ?: 0.0) * it.servings } / div
                            val cal = ingredients.sumOf { (foodsById[it.foodId]?.calories ?: 0.0) * it.servings } / div
                            if (complete) MacroPills(p, c, f, cal)
                            else if (foods != null) Text(
                                "Replace or remove missing ingredients before saving.",
                                color = MaterialTheme.colorScheme.error
                            )
                            HorizontalDivider()
                            ingredients.forEach { ing ->
                                val food = foodsById[ing.foodId]
                                if (food == null) {
                                    if (foods != null) MissingIngredientRow(
                                        servings = ing.servings,
                                        foods = foods.orEmpty(),
                                        onReplace = { viewModel.replaceIngredient(ing.foodId, it) },
                                        onRemove = { viewModel.removeIngredient(ing.foodId) }
                                    )
                                    HorizontalDivider()
                                    return@forEach
                                }
                                val size = food.servingSize
                                val unit = food.servingUnit
                                IngredientDisplayRow(
                                    icon = foodIcon(food.emoji, ing.name),
                                    name = ing.name,
                                    amountLabel = "${amountText(ing.servings * size / div)} $unit",
                                    protein = food.proteinG * ing.servings / div,
                                    carb = food.carbG * ing.servings / div,
                                    fat = food.fatG * ing.servings / div,
                                    calories = food.calories * ing.servings / div,
                                    onClick = { editingId = ing.foodId }
                                )
                                HorizontalDivider()
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    "For each ingredient, tap to set how much of it the whole recipe uses. A cooked weight " +
                        "lets you later log by grams of the finished dish.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            initial?.let { saved ->
                item {
                    Button(
                        onClick = {
                            pendingDelete = DeleteRequest(saved.name) {
                                viewModel.deleteRecipe(onSaved)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Delete Recipe", color = MaterialTheme.colorScheme.onError)
                    }
                }
            }
        }
    }

    val ed = ingredients.firstOrNull { it.foodId == editingId }
    if (ed != null) {
        val food = foodsById[ed.foodId]
        val size = food?.servingSize ?: 1.0
        val unit = food?.servingUnit ?: "serving"
        // The edit dialog always works in whole-recipe terms, regardless of the per-serving view.
        EditAmountDialog(
            name = ed.name,
            unit = unit,
            initialAmount = ed.servings * size,
            onDismiss = { editingId = null },
            onConfirm = { amt ->
                if (size > 0.0) viewModel.setServings(ed.foodId, amt / size)
                editingId = null
            },
            onRemove = {
                viewModel.removeIngredient(ed.foodId)
                editingId = null
            }
        )
    }
}
