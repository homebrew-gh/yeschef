package app.yeschef.ui.mealplan

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.yeschef.data.cook.formatAmount
import app.yeschef.ui.SectionLabel

/** A dish of the meal being logged, with the servings already logged for it (0 for none). */
data class EatenDish(val recipeId: String, val name: String, val logged: Double)

private const val SERVING_STEP = 0.5

/** "I ate this": how many servings of each dish you had. A dish set to 0 isn't logged. */
@Composable
fun EatenContent(
    title: String,
    whenText: String,
    dishes: List<EatenDish>,
    onSave: (Map<String, Double>) -> Unit,
    onCancel: () -> Unit,
) {
    val alreadyLogged = dishes.any { it.logged > 0 }
    val servings = remember(dishes) {
        mutableStateMapOf<String, Double>().apply {
            dishes.forEach { put(it.recipeId, if (alreadyLogged) it.logged else 1.0) }
        }
    }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 20.dp))
        Text(
            "Logs what you had $whenText, so your assistant can add up your calories and macros.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp),
        )
        SectionLabel("Servings you ate")
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            dishes.forEach { dish ->
                val amount = servings[dish.recipeId] ?: 0.0
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        dish.name,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (amount > 0) colors.onSurface else colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                    )
                    FilledTonalIconButton(
                        onClick = { servings[dish.recipeId] = (amount - SERVING_STEP).coerceAtLeast(0.0) },
                        enabled = amount > 0,
                    ) { Icon(Icons.Filled.Remove, "Less ${dish.name}") }
                    Text(
                        formatAmount(amount),
                        style = MaterialTheme.typography.titleLarge,
                        color = if (amount > 0) colors.primary else colors.outline,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(min = 52.dp),
                    )
                    FilledTonalIconButton(onClick = { servings[dish.recipeId] = amount + SERVING_STEP }) {
                        Icon(Icons.Filled.Add, "More ${dish.name}")
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (alreadyLogged) {
                TextButton(onClick = { onSave(dishes.associate { it.recipeId to 0.0 }) }) { Text("Didn't eat it", color = colors.error) }
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onCancel) { Text("Cancel") }
            Button(
                onClick = { onSave(servings.toMap()) },
                enabled = dishes.any { (servings[it.recipeId] ?: 0.0) != it.logged } && (alreadyLogged || servings.values.any { it > 0 }),
            ) { Text("Save") }
        }
    }
}
