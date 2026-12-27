package com.dirac.mactrack.ui.feature.meals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.dirac.mactrack.ui.theme.ThemeViewModel

private fun amountText(x: Double): String =
    if (x % 1.0 == 0.0) x.toInt().toString() else (kotlin.math.round(x * 100.0) / 100.0).toString()

// Create Meal: a labeled batch of foods logged together in one tap. The "+" / "Add Food" buttons open
// the food-search screen in picker mode (onAddFoods); picks land in the shared draft and show up here
// as rows with each food's amount and macro contribution, plus a macro-summary pill row. Tap a row to
// change how much of that food the meal uses, or remove it.
@Composable
fun MealsScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onAddFoods: () -> Unit = {},
    onSaved: () -> Unit = {}
) {
    val viewModel: MealsViewModel = viewModel(factory = MealsViewModel.Factory)
    var pendingDelete by remember { mutableStateOf<DeleteRequest?>(null) }
    pendingDelete?.let { DeleteConfirmation(it) { pendingDelete = null } }
    val foods by viewModel.foods.collectAsState()
    val ingredients by viewModel.ingredients.collectAsState()
    val initialName by viewModel.initialName.collectAsState()
    val recurring by viewModel.recurring.collectAsState()
    val themeViewModel: ThemeViewModel = viewModel(factory = ThemeViewModel.Factory)
    val weekStart by themeViewModel.weekStart.collectAsState()

    var mealName by rememberSaveable { mutableStateOf("") }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }

    // When editing, seed the name once from the loaded meal.
    var seeded by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(initialName) {
        val n = initialName
        if (n != null && !seeded) { mealName = n; seeded = true }
    }

    val foodsById = foods.orEmpty().associateBy { it.id }
    val complete = foods != null && ingredients.all { it.foodId in foodsById }
    val canSave = complete && mealName.isNotBlank() && ingredients.isNotEmpty()

    Column(modifier = modifier.fillMaxSize()) {
        CreateTopBar(
            title = if (viewModel.isEditing) "Edit Meal" else "Create Meal",
            onBack = onBack,
            saveEnabled = canSave,
            onSave = { viewModel.saveMeal(mealName, ingredients.map { it.foodId to it.servings }, onSaved) }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                TrackerPanel(modifier = Modifier.fillMaxWidth()) {
                    LabeledFieldRow(label = "Name") {
                        InlineValueField(
                            value = mealName,
                            onValueChange = { mealName = it },
                            placeholder = "Name",
                            modifier = Modifier.fillMaxWidth(0.6f)
                        )
                    }
                }
            }

            item {
                TrackerPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionCardHeader("Foods", onAddFoods)
                        if (ingredients.isEmpty()) {
                            BuilderEmptyState(
                                if (viewModel.isEditing) "Add at least one food to save and log this meal."
                                else "Add foods to start building your meal",
                                "Add Food", onAddFoods
                            )
                        } else {
                            val p = ingredients.sumOf { (foodsById[it.foodId]?.proteinG ?: 0.0) * it.servings }
                            val c = ingredients.sumOf { (foodsById[it.foodId]?.carbG ?: 0.0) * it.servings }
                            val f = ingredients.sumOf { (foodsById[it.foodId]?.fatG ?: 0.0) * it.servings }
                            val cal = ingredients.sumOf { (foodsById[it.foodId]?.calories ?: 0.0) * it.servings }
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
                                    amountLabel = "${amountText(ing.servings * size)} $unit",
                                    protein = food.proteinG * ing.servings,
                                    carb = food.carbG * ing.servings,
                                    fat = food.fatG * ing.servings,
                                    calories = food.calories * ing.servings,
                                    onClick = { editingId = ing.foodId }
                                )
                                HorizontalDivider()
                            }
                        }
                    }
                }
            }

            if (initialName != null) item {
                RecurringSection(recurring, weekStart, viewModel::saveRecurring, viewModel::removeRecurring)
            }

            item {
                Text(
                    "A meal is a labeled batch of foods you log together in one tap.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            initialName?.let { saved ->
                item {
                    Button(
                        onClick = {
                            pendingDelete = DeleteRequest(saved) {
                                viewModel.deleteMeal(onSaved)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Delete Meal", color = MaterialTheme.colorScheme.onError)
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
