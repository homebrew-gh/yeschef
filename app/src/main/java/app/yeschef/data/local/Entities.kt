package app.yeschef.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey val id: String,
    val slug: String,
    val name: String,
    val description: String?,
    val totalTime: String?,
    val recipeYield: String?,
    /** Full recipe JSON from Mealie, cached once the recipe has been opened or planned. */
    val detailJson: String?,
    /** Mealie category names, newline-separated. Categories are the cookbook's chapters. */
    val categories: String = "",
    /** Mealie tag names, newline-separated (protein, style). */
    val tags: String = "",
    val rating: Double? = null,
    /** ISO date-time it was last cooked, or null if never. */
    val lastMade: String? = null,
    val dateAdded: String? = null,
)

@Entity(tableName = "shopping_lists")
data class ShoppingListEntity(
    @PrimaryKey val id: String,
    val name: String,
    /** JSON object of labelId -> position, from the list's label settings. */
    val labelOrderJson: String,
    /** JSON object of recipeId -> recipe name, for recipes added to this list. */
    val recipeNamesJson: String = "{}",
)

@Entity(tableName = "shopping_items", indices = [Index("listId")])
data class ShoppingItemEntity(
    @PrimaryKey val id: String,
    val listId: String,
    val text: String,
    val note: String?,
    val checked: Boolean,
    val position: Int,
    val labelId: String?,
    val labelName: String?,
    val labelColor: String?,
    /** The item exactly as Mealie returned it; null for items created offline. */
    val rawJson: String?,
    /** True while a local change has not reached the server yet. */
    val pending: Boolean,
    /** Comma-separated ids of the recipes this item came from. */
    val recipeIds: String = "",
)

@Entity(tableName = "meal_plan")
data class MealPlanEntity(
    /** Mealie's id; negative for an entry added offline that hasn't reached Mealie yet. */
    @PrimaryKey val id: Int,
    /** ISO date, yyyy-MM-dd. */
    val date: String,
    val entryType: String,
    val title: String?,
    val text: String?,
    val recipeId: String?,
    val recipeSlug: String?,
    val recipeName: String?,
)

/** A dish logged as eaten: a timeline entry on its recipe in Mealie, kept here to show it on the plan. */
@Entity(tableName = "eaten")
data class EatenEntity(
    /** Mealie's timeline entry id; starts with "local-" until Mealie has it. */
    @PrimaryKey val id: String,
    val recipeId: String,
    /** ISO date, yyyy-MM-dd. */
    val date: String,
    val meal: String,
    val servings: Double,
)

/** A queued edit, replayed in order against Mealie when the server is reachable. */
@Entity(tableName = "pending_ops")
data class PendingOpEntity(
    @PrimaryKey(autoGenerate = true) val opId: Long = 0,
    val kind: String,
    val itemId: String,
    val listId: String,
    val createdAt: Long = System.currentTimeMillis(),
) {
    companion object {
        const val SET_CHECKED = "set_checked"
        const val CREATE = "create"
        /** Send a synced item's edited fields (the amount still to buy); its rawJson already holds them. */
        const val UPDATE_ITEM = "update_item"
        /** Mark a recipe cooked: itemId is the slug, listId holds the ISO timestamp. */
        const val LAST_MADE = "last_made"
        /** Delete a shopping item on the server; the local row is already gone. */
        const val DELETE_ITEM = "delete_item"
        /** Set a recipe's categories and tags: itemId is the slug, listId holds {"c":[...],"t":[...]} names. */
        const val SET_ORGANIZERS = "set_organizers"
        /** Save a hand edit of a recipe: itemId is the recipe id, listId holds a RecipeChange as JSON. */
        const val SAVE_RECIPE = "save_recipe"
        /** Add a recipe to a shopping list: itemId is the recipe id, listId holds a ListAddition as JSON. */
        const val ADD_RECIPE_TO_LIST = "add_recipe_to_list"
        /** Move a meal plan entry: itemId is its id, listId holds {"d":date,"t":entryType}. */
        const val MEAL_MOVE = "meal_move"
        /** Delete a meal plan entry; the local row is already gone. */
        const val MEAL_DELETE = "meal_delete"
        /** Create a meal plan entry made offline: itemId is its local (negative) id. */
        const val MEAL_ADD = "meal_add"
        /** Save cook-mode notes to a recipe's timeline: itemId is the recipe id, listId holds a TimelineNote as JSON. */
        const val COOK_NOTES = "cook_notes"
        /** Log a dish as eaten: itemId is the local id of its row in the eaten table, sent as it is at sync time. */
        const val EATEN_ADD = "eaten_add"
        /** Take back an eaten entry: itemId is its timeline entry id in Mealie; the local row is already gone. */
        const val EATEN_DELETE = "eaten_delete"
        /** Permanently delete a recipe on the server: itemId is the slug; the local row is already gone. */
        const val DELETE_RECIPE = "delete_recipe"
    }
}
