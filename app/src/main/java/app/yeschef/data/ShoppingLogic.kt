package app.yeschef.data

import app.yeschef.data.cook.leadingAmount
import app.yeschef.data.cook.scaleIngredient
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

/** One row on the shopping screen. Pure data so the sorting can be unit tested. */
data class ShoppingRow(
    val id: String,
    val text: String,
    val checked: Boolean,
    val position: Int,
    val labelId: String?,
    val labelName: String?,
    val labelColor: String?,
    val pending: Boolean,
    /** Recipes this item came from; empty for items added by hand. */
    val recipeIds: List<String> = emptyList(),
    /** Set on the Shopping Day view only: the list this item lives on. */
    val listId: String? = null,
    val listName: String? = null,
)

data class ShoppingSection(
    val labelName: String,
    val labelColor: String?,
    val rows: List<ShoppingRow>,
)

const val UNLABELED = "Other"

/**
 * Groups unchecked items into store sections (Mealie labels), ordered by the list's
 * label settings (the order you arranged in Mealie, i.e. your walk through the store).
 * Labels without a setting come after, alphabetically; unlabeled items come last.
 * Checked items are returned separately so the UI can tuck them away at the bottom.
 */
fun groupForShopping(
    rows: List<ShoppingRow>,
    labelOrder: Map<String, Int>,
): Pair<List<ShoppingSection>, List<ShoppingRow>> {
    val (checked, open) = rows.partition { it.checked }
    val sections = open
        .groupBy { it.labelId }
        .map { (labelId, items) ->
            val first = items.first()
            Triple(
                labelId,
                ShoppingSection(
                    labelName = first.labelName ?: UNLABELED,
                    labelColor = first.labelColor,
                    rows = items.sortedWith(compareBy<ShoppingRow> { it.position }.thenBy { it.text.lowercase() }),
                ),
                labelId?.let { labelOrder[it] },
            )
        }
        .sortedWith(
            compareBy<Triple<String?, ShoppingSection, Int?>> {
                when {
                    it.first == null -> 2
                    it.third == null -> 1
                    else -> 0
                }
            }.thenBy { it.third ?: 0 }.thenBy { it.second.labelName.lowercase() },
        )
        .map { it.second }
    return sections to checked.sortedBy { it.text.lowercase() }
}

/** Best human-readable text for a Mealie shopping item. */
fun itemText(display: String?, note: String?, foodName: String?, quantity: Double?): String {
    display?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    val name = listOfNotNull(foodName?.trim()?.takeIf { it.isNotEmpty() }, note?.trim()?.takeIf { it.isNotEmpty() })
        .joinToString(" ")
    val qty = quantity?.takeIf { it > 0 && it != 1.0 }?.let { formatQuantity(it) }
    return listOfNotNull(qty, name.ifEmpty { null }).joinToString(" ").ifEmpty { "(unnamed item)" }
}

fun formatQuantity(q: Double): String =
    if (q % 1.0 == 0.0) q.toLong().toString() else "%.2f".format(q).trimEnd('0').trimEnd('.')

/** Returns a copy of a Mealie item JSON object with `checked` replaced. */
fun JsonObject.withChecked(checked: Boolean): JsonObject =
    JsonObject(this + ("checked" to JsonPrimitive(checked)))

/**
 * How much of an item the list calls for, for "I have some". Usually Mealie's quantity;
 * for a typed-in item with no food ("3 bell peppers", quantity 1) it's the number in the note.
 */
data class ItemAmount(val quantity: Double, val inNote: Boolean) {
    /** Whole steps for counts of things, quarters for small or fractional amounts (1½ cups). */
    val step: Double get() = if (quantity >= 2 && quantity % 1.0 == 0.0) 1.0 else 0.25
}

/** The amount on a Mealie item that can be cut down, or null when there's nothing to cut (just "1 onion", "paper towels"). */
fun itemAmount(raw: JsonObject): ItemAmount? {
    val quantity = (raw["quantity"] as? JsonPrimitive)?.doubleOrNull ?: 0.0
    val hasFood = raw.string("foodId") != null || (raw["food"] != null && raw["food"] !is JsonNull)
    val hasUnit = raw.string("unitId") != null || (raw["unit"] != null && raw["unit"] !is JsonNull)
    if (!hasFood && quantity == 1.0) {
        leadingAmount(raw.string("note").orEmpty())?.let { return ItemAmount(it, inNote = true) }
    }
    if (quantity <= 0 || (quantity == 1.0 && !hasUnit)) return null
    return ItemAmount(quantity, inNote = false)
}

/**
 * The item with [need] as what's still to buy. Mealie rebuilds the display text from the
 * quantity, so the stale one is dropped.
 */
fun JsonObject.withNeeded(amount: ItemAmount, need: Double): JsonObject {
    val out = toMutableMap()
    out.remove("display")
    if (amount.inNote) {
        out["note"] = JsonPrimitive(scaleIngredient(string("note").orEmpty(), need / amount.quantity))
    } else {
        out["quantity"] = JsonPrimitive(need)
    }
    return JsonObject(out)
}

/** The row text to show until the next sync brings Mealie's own. */
fun neededText(text: String, amount: ItemAmount, need: Double, oldNote: String?, newNote: String?): String =
    if (amount.inNote && !oldNote.isNullOrEmpty() && newNote != null && oldNote in text) {
        text.replace(oldNote, newNote)
    } else {
        scaleIngredient(text, need / amount.quantity)
    }

/**
 * Gives each recipe on a list a colour slot, in a stable order (by name), so two
 * recipes on the same list never share a colour until the palette runs out.
 */
fun assignRecipeColors(recipeNames: Map<String, String>, paletteSize: Int): Map<String, Int> =
    recipeNames.entries
        .sortedWith(compareBy({ it.value.lowercase() }, { it.key }))
        .mapIndexed { i, e -> e.key to i % paletteSize }
        .toMap()

fun parseRecipeIds(csv: String): List<String> = csv.split(',').map { it.trim() }.filter { it.isNotEmpty() }

/**
 * Store-section order for several lists shown together (Shopping Day). The first list's
 * order wins; labels only later lists have go after it, in those lists' own order.
 */
fun mergeLabelOrders(orders: List<Map<String, Int>>): Map<String, Int> {
    val merged = LinkedHashMap<String, Int>()
    for (order in orders) {
        val base = (merged.values.maxOrNull() ?: -1) + 1
        for ((label, pos) in order.entries.sortedBy { it.value }) {
            if (label !in merged) merged[label] = base + pos
        }
    }
    return merged
}
