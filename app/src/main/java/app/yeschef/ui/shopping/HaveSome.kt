package app.yeschef.ui.shopping

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.yeschef.data.ItemAmount
import app.yeschef.data.cook.formatAmount
import app.yeschef.ui.SectionLabel

/**
 * "I have some": long-press an item with an amount to say how much is still to buy
 * (the list wants 3 bell peppers, you have 2, so buy 1). Moving it to another aisle
 * lives here too, since that's the other long-press action.
 */
@Composable
fun HaveSomeContent(
    itemText: String,
    amount: ItemAmount,
    onSave: (Double) -> Unit,
    onMoveAisle: () -> Unit,
    onCancel: () -> Unit,
    initialNeed: Double = amount.quantity,
) {
    var need by rememberSaveable { mutableDoubleStateOf(initialNeed) }
    val step = amount.step
    val have = amount.quantity - need
    Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
        Text(itemText, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 20.dp))
        Text(
            "Have some already? Set how many you still need to buy.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp),
        )
        SectionLabel("Still need")
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalIconButton(onClick = { need = (need - step).coerceAtLeast(step) }, enabled = need - step >= step - 1e-9) {
                Icon(Icons.Filled.Remove, "Less")
            }
            Text(
                formatAmount(need),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 96.dp).padding(horizontal = 12.dp),
            )
            FilledTonalIconButton(onClick = { need += step }) { Icon(Icons.Filled.Add, "More") }
        }
        Text(
            when {
                have > 1e-9 -> "The list called for ${formatAmount(amount.quantity)}, so you have ${formatAmount(have)}."
                have < -1e-9 -> "That's ${formatAmount(-have)} more than the list called for."
                else -> "The list calls for ${formatAmount(amount.quantity)}. Got them all? Just tick it off."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp),
        )
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onMoveAisle, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Icon(Icons.Filled.Storefront, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text("Move to aisle")
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onCancel) { Text("Cancel") }
            Button(onClick = { onSave(need) }, enabled = kotlin.math.abs(need - amount.quantity) > 1e-9) { Text("Save") }
        }
    }
}
