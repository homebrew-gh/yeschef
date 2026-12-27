package app.yeschef.data

import app.yeschef.data.local.EatenEntity
import app.yeschef.data.local.MealPlanEntity
import app.yeschef.data.local.PendingOpEntity
import app.yeschef.data.local.RecipeEntity
import app.yeschef.data.local.ShoppingItemEntity
import app.yeschef.data.local.ShoppingListEntity
import app.yeschef.data.local.YesChefDb
import app.yeschef.data.remote.LabelDto
import app.yeschef.data.remote.LastMadeBody
import kotlinx.serialization.json.JsonPrimitive
import app.yeschef.data.remote.MealieApi
import app.yeschef.data.remote.OrganizerDto
import app.yeschef.data.remote.MealieJson
import app.yeschef.data.remote.NewShoppingItem
import app.yeschef.data.remote.RecipeDetailDto
import app.yeschef.data.remote.ShoppingItemDto
import app.yeschef.data.remote.TimelineEventDto
import app.yeschef.data.remote.ParseIngredientsBody
import app.yeschef.data.cook.scaleIngredient
import app.yeschef.data.cook.CookNotes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.encodeToString
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import java.io.IOException
import java.time.LocalDate
import java.util.UUID

sealed interface SyncState {
    data object Idle : SyncState
    data object Syncing : SyncState
    data class Synced(val at: Long) : SyncState
    /** Server unreachable (VPN down, no signal). Local data and queued edits are kept. */
    data class Offline(val message: String) : SyncState
    data class Failed(val message: String) : SyncState
}

/**
 * Single source of truth for the UI is the local Room database. The server is
 * pulled in full on each sync (Mealie has no "changed since" query for these
 * endpoints, and one person's data is small), after queued edits are pushed.
 */
class Repository(
    private val db: YesChefDb,
    private val apiProvider: () -> MealieApi?,
    private val importApiProvider: () -> MealieApi? = apiProvider,
) {
    private val syncMutex = Mutex()
    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    // ---- Reads (always local) ----

    fun recipes(): Flow<List<RecipeEntity>> = db.recipes().observeAll()

    fun recipe(slug: String): Flow<Pair<RecipeEntity?, RecipeDetailDto?>> =
        db.recipes().observe(slug).map { entity ->
            entity to entity?.detailJson?.let { runCatching { MealieJson.decodeFromString<RecipeDetailDto>(it) }.getOrNull() }
        }

    fun shoppingLists(): Flow<List<ShoppingListEntity>> = db.shopping().observeLists()

    fun shoppingItems(listId: String): Flow<List<ShoppingItemEntity>> = db.shopping().observeItems(listId)

    fun mealPlan(from: LocalDate): Flow<List<MealPlanEntity>> = db.mealPlan().observeFrom(from.toString())

    /** Dishes logged as eaten since [from] by the signed-in user. */
    fun eaten(from: LocalDate): Flow<List<EatenEntity>> = db.eaten().observeFrom(from.toString())

    fun pendingCount(): Flow<Int> = db.shopping().observePendingCount()

    // ---- Local edits (queued) ----

    suspend fun setChecked(itemId: String, checked: Boolean) {
        val dao = db.shopping()
        val item = dao.item(itemId) ?: return
        dao.upsertItem(item.copy(checked = checked, pending = true))
        // Items created offline are sent whole by their CREATE op, with their latest state.
        if (item.rawJson != null) {
            dao.enqueue(PendingOpEntity(kind = PendingOpEntity.SET_CHECKED, itemId = itemId, listId = item.listId))
        }
    }

    /** What "I have some" can cut down on this item; null when it has no amount to cut. */
    suspend fun amountOf(itemId: String): ItemAmount? {
        val raw = db.shopping().item(itemId)?.rawJson ?: return null
        return runCatching { itemAmount(MealieJson.parseToJsonElement(raw).jsonObject) }.getOrNull()
    }

    /** "I have some": sets how much of an item is still to buy. Works offline; Mealie gets it on the next sync. */
    suspend fun setNeeded(itemId: String, need: Double) {
        val dao = db.shopping()
        val item = dao.item(itemId) ?: return
        val raw = item.rawJson?.let { MealieJson.parseToJsonElement(it).jsonObject } ?: return
        val amount = itemAmount(raw) ?: return
        if (need <= 0 || need == amount.quantity) return
        val updated = raw.withNeeded(amount, need)
        val note = updated.string("note")
        dao.upsertItem(
            item.copy(
                text = neededText(item.text, amount, need, raw.string("note"), note),
                note = note,
                rawJson = updated.toString(),
                pending = true,
            ),
        )
        dao.enqueue(PendingOpEntity(kind = PendingOpEntity.UPDATE_ITEM, itemId = itemId, listId = item.listId))
    }

    suspend fun addItem(listId: String, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val id = "local-" + UUID.randomUUID()
        val dao = db.shopping()
        dao.upsertItem(
            ShoppingItemEntity(
                id = id, listId = listId, text = trimmed, note = trimmed, checked = false,
                position = Int.MAX_VALUE, labelId = null, labelName = null, labelColor = null,
                rawJson = null, pending = true,
            ),
        )
        dao.enqueue(PendingOpEntity(kind = PendingOpEntity.CREATE, itemId = id, listId = listId))
    }

    /** Takes everything ticked off this list. Works offline; deletes reach Mealie on the next sync. */
    suspend fun clearChecked(listId: String) {
        val dao = db.shopping()
        for (item in dao.checkedItems(listId)) {
            dao.deleteItem(item.id)
            if (item.rawJson == null) {
                dao.deleteOpsFor(item.id) // never reached the server, so nothing to delete there
            } else {
                dao.enqueue(PendingOpEntity(kind = PendingOpEntity.DELETE_ITEM, itemId = item.id, listId = listId))
            }
        }
    }

    /** Unticks everything on this list, for lists that get reused (staples). */
    suspend fun uncheckAll(listId: String) {
        for (item in db.shopping().checkedItems(listId)) setChecked(item.id, false)
    }

    // List management needs the server: Mealie owns the list ids.

    /** Creates a list on the server and returns its id. */
    suspend fun createList(name: String): String? {
        val api = apiProvider() ?: error("Not connected")
        val created = api.createShoppingList(JsonObject(mapOf("name" to JsonPrimitive(name.trim()))))
        sync()
        return created.string("id")
    }

    suspend fun renameList(id: String, name: String) {
        val api = apiProvider() ?: error("Not connected")
        val raw = api.shoppingListRaw(id)
        api.updateShoppingList(id, JsonObject(raw + ("name" to JsonPrimitive(name.trim()))))
        sync()
    }

    suspend fun deleteList(id: String) {
        val api = apiProvider() ?: error("Not connected")
        api.deleteShoppingList(id)
        sync()
    }

    /**
     * Sets a recipe's categories (its chapter) and tags by name. Shown at once and
     * sent with the next sync; names Mealie doesn't have yet are created then.
     */
    suspend fun setOrganizers(slug: String, categories: List<String>, tags: List<String>) {
        db.recipes().setOrganizers(slug, categories.joinToString("\n"), tags.joinToString("\n"))
        val payload = OrganizerChange(categories, tags)
        db.shopping().enqueue(
            PendingOpEntity(kind = PendingOpEntity.SET_ORGANIZERS, itemId = slug, listId = MealieJson.encodeToString(payload)),
        )
    }

    private suspend fun pushOrganizers(api: MealieApi, slug: String, json: String) {
        val change = MealieJson.decodeFromString<OrganizerChange>(json)
        suspend fun resolve(
            names: List<String>,
            existing: suspend () -> List<OrganizerDto>,
            create: suspend (JsonObject) -> OrganizerDto,
        ): JsonArray {
            val known = if (names.isEmpty()) emptyMap() else existing().associateBy { it.name.lowercase() }
            return JsonArray(
                names.map { name ->
                    val o = known[name.lowercase()] ?: create(JsonObject(mapOf("name" to JsonPrimitive(name))))
                    JsonObject(mapOf("id" to JsonPrimitive(o.id), "name" to JsonPrimitive(o.name), "slug" to JsonPrimitive(o.slug)))
                },
            )
        }
        val categories = resolve(change.c, { api.categories().items }, { api.createCategory(it) })
        val tags = resolve(change.t, { api.tags().items }, { api.createTag(it) })
        api.patchRecipe(slug, JsonObject(mapOf("recipeCategory" to categories, "tags" to tags)))
    }

    /**
     * Saves a hand edit of a recipe. Shown at once and sent with the next sync, so it
     * works offline. Mealie re-reads new and changed ingredient lines when it gets them,
     * so they scale and go on the shopping list like any other.
     */
    suspend fun saveRecipe(slug: String, detail: RecipeDetailDto, draft: RecipeDraft): Boolean {
        val change = draft.changesFrom(detail) ?: return false
        val updated = detail.withChange(change)
        db.recipes().setDetail(slug, MealieJson.encodeToString(updated))
        db.recipes().setSummary(slug, updated.name, updated.description, updated.totalTime, updated.recipeYield)
        db.shopping().enqueue(
            PendingOpEntity(kind = PendingOpEntity.SAVE_RECIPE, itemId = detail.id, listId = MealieJson.encodeToString(change)),
        )
        return true
    }

    /** The slug a recipe has now (Mealie changes it when the recipe is renamed). */
    suspend fun slugOf(recipeId: String): String? = db.recipes().byId(recipeId)?.slug

    private suspend fun pushRecipe(api: MealieApi, json: String) {
        val change = MealieJson.decodeFromString<RecipeChange>(json)
        val raw = api.recipeRaw(change.recipeId)
        val oldSlug = raw.string("slug")
        val parsed = parseLines(api, change)
        val saved = api.patchRecipeJson(change.recipeId, buildRecipePatch(raw, change, parsed))
        val detail = MealieJson.decodeFromJsonElement<RecipeDetailDto>(saved)
        db.recipes().setSlugAndDetail(detail.id, detail.slug, MealieJson.encodeToString(detail))
        if (oldSlug != null && oldSlug != detail.slug) db.shopping().renameRecipeOps(oldSlug, detail.slug)
    }

    /**
     * Runs Mealie's parser over the new and changed lines (using AI when enabled),
     * validating fuzzy food matches via [FoodMatch.ownFoodText] and resolving against
     * Mealie's full foods/units catalog (including aliases and plurals).
     */
    private suspend fun parseLines(api: MealieApi, change: RecipeChange): Map<Int, JsonObject> {
        val lines = change.ingredients ?: return emptyMap()
        val todo = change.linesToParse()
        if (todo.isEmpty()) return emptyMap()
        val ai = runCatching { AiStatus.from(api.groupSelf()).enabled }.getOrDefault(false)
        val results = parseTexts(api, todo.map { lines[it].text }, ai)
        val foods = Lookup({ api.foods().items }, { api.createFood(it) })
        val units = Lookup({ api.units().items }, { api.createUnit(it) })
        return todo.mapIndexed { n, index ->
            val text = lines[index].text
            val ing = results.getOrNull(n)?.get("ingredient") as? JsonObject
            val note = ing?.string("note")
            val unitObj = ing?.get("unit") as? JsonObject
            val unit = unitObj?.let { if (it.needsId()) units.resolve(it) else it }
            val food = resolveValidatedFood(text, ing?.get("food") as? JsonObject, note, unitObj, foods)
            index to parsedIngredient(ing, text, food, unit)
        }.toMap()
    }

    /** Resolves a parsed food against Mealie's catalog, rejecting bad fuzzy matches via [FoodMatch.ownFoodText]. */
    private suspend fun resolveValidatedFood(
        text: String,
        parsedFood: JsonObject?,
        note: String?,
        unit: JsonObject?,
        foods: Lookup,
    ): JsonObject? {
        if (parsedFood == null) return null
        var food = when {
            parsedFood.string("id") != null -> foods.byId(parsedFood.string("id")!!) ?: parsedFood
            parsedFood.needsId() -> foods.resolve(parsedFood)
            else -> return null
        }
        val own = FoodMatch.ownFoodText(text, food, note, unit)
        if (own != null) {
            food = foods.resolve(JsonObject(mapOf("name" to JsonPrimitive(own))))
        }
        return food
    }

    /** Finds a food or unit by normalized name, plural, abbreviation, or alias, creating it once if Mealie has none. */
    private class Lookup(val all: suspend () -> List<JsonObject>, val create: suspend (JsonObject) -> JsonObject) {
        private var known: MutableList<JsonObject>? = null
        private suspend fun list(): MutableList<JsonObject> = known ?: all().toMutableList().also { known = it }
        suspend fun byId(id: String): JsonObject? = list().firstOrNull { it.string("id") == id }
        suspend fun resolve(o: JsonObject): JsonObject {
            val name = o.string("name")!!.trim()
            val items = list()
            FoodMatch.findMatchingFood(name, items)?.let { return it }
            return create(JsonObject(mapOf("name" to JsonPrimitive(name)))).also { items += it }
        }
    }

    /**
     * Adds a recipe's ingredients to a shopping list, scaled, leaving out the ones in
     * [skip] (indexes into the recipe's ingredients). The lines show on the list at once;
     * Mealie merges them with what's there on the next sync.
     */
    suspend fun addRecipeToList(listId: String, detail: RecipeDetailDto, scale: Double, skip: Set<Int>) {
        val keep = detail.recipeIngredient.withIndex().filter { (i, ing) -> i !in skip && !isHeadingOnly(ing) }
        if (keep.isEmpty()) return
        val dao = db.shopping()
        val localIds = keep.map { (_, ing) ->
            val text = scaleIngredient(ingredientLineText(ing), scale)
            val id = "local-" + UUID.randomUUID()
            dao.upsertItem(
                ShoppingItemEntity(
                    id = id, listId = listId, text = text, note = text, checked = false,
                    position = Int.MAX_VALUE, labelId = null, labelName = null, labelColor = null,
                    rawJson = null, pending = true, recipeIds = detail.id,
                ),
            )
            id
        }
        val addition = ListAddition(
            list = listId, scale = scale,
            refs = keep.mapNotNull { it.value.referenceId }, indexes = keep.filter { it.value.referenceId == null }.map { it.index },
            local = localIds,
        )
        dao.enqueue(PendingOpEntity(kind = PendingOpEntity.ADD_RECIPE_TO_LIST, itemId = detail.id, listId = MealieJson.encodeToString(addition)))
    }

    private suspend fun pushListAddition(api: MealieApi, recipeId: String, json: String) {
        val add = MealieJson.decodeFromString<ListAddition>(json)
        val raw = api.recipeRaw(recipeId)
        val ingredients = (raw["recipeIngredient"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
        val picked = selectIngredients(ingredients, add.refs.toSet(), add.indexes.toSet())
        if (picked.isNotEmpty()) {
            api.addRecipesToList(
                add.list,
                JsonArray(
                    listOf(
                        JsonObject(
                            mapOf(
                                "recipeId" to JsonPrimitive(recipeId),
                                "recipeIncrementQuantity" to JsonPrimitive(add.scale),
                                "recipeIngredients" to JsonArray(picked),
                            ),
                        ),
                    ),
                ),
            )
        }
        // The server's lines arrive with the pull; until then the stand-ins showed them.
        add.local.forEach { db.shopping().deleteItem(it) }
    }

    /**
     * Saves cook-mode notes to the recipe's timeline in Mealie as one "Cook notes" entry.
     * Queued like other edits, so it works offline and goes with the next sync, and shown
     * right away in the recipe's local cook log.
     */
    suspend fun saveCookNotes(recipeId: String, message: String) {
        val now = java.time.OffsetDateTime.now().toString()
        val note = TimelineNote(now, message)
        db.recipes().byId(recipeId)?.let { entity ->
            val current = entity.detailJson?.let { runCatching { MealieJson.decodeFromString<RecipeDetailDto>(it) }.getOrNull() }
            if (current != null) {
                val entry = TimelineEventDto(
                    id = "local-" + UUID.randomUUID(),
                    recipeId = recipeId,
                    subject = CookNotes.SUBJECT,
                    eventType = "comment",
                    eventMessage = message,
                    timestamp = now,
                )
                db.recipes().setDetail(entity.slug, MealieJson.encodeToString(current.copy(timeline = listOf(entry) + current.timeline)))
            }
        }
        db.shopping().enqueue(
            PendingOpEntity(kind = PendingOpEntity.COOK_NOTES, itemId = recipeId, listId = MealieJson.encodeToString(note)),
        )
    }

    /** Marks a recipe as cooked now. Shown at once; sent to Mealie with the next sync. */
    suspend fun markCooked(slug: String) {
        val now = java.time.OffsetDateTime.now().toString()
        db.recipes().setLastMade(slug, now)
        db.shopping().enqueue(PendingOpEntity(kind = PendingOpEntity.LAST_MADE, itemId = slug, listId = now))
    }

    /**
     * Logs what was eaten at a meal: [servings] is recipe id to servings, and replaces what was
     * logged for those dishes at that meal before (0 takes a dish off). Each dish is one entry on its
     * recipe's timeline in Mealie, where an assistant can read it. Works offline.
     */
    suspend fun setEaten(date: LocalDate, meal: String, servings: Map<String, Double>) {
        val dao = db.eaten()
        val before = dao.forMeal(date.toString(), meal).filter { it.recipeId in servings }
        val keep = before.filter { servings[it.recipeId] == it.servings }.distinctBy { it.recipeId }
        for (e in before - keep.toSet()) {
            dao.delete(e.id)
            if (e.id.startsWith("local-")) {
                db.shopping().deleteOpsFor(e.id) // never reached the server, so nothing to delete there
            } else {
                db.shopping().enqueue(PendingOpEntity(kind = PendingOpEntity.EATEN_DELETE, itemId = e.id, listId = ""))
            }
        }
        val kept = keep.map { it.recipeId }.toSet()
        for ((recipeId, amount) in servings) {
            if (amount <= 0 || recipeId in kept) continue
            val id = "local-" + UUID.randomUUID()
            dao.insert(listOf(EatenEntity(id, recipeId, date.toString(), meal, amount)))
            db.shopping().enqueue(PendingOpEntity(kind = PendingOpEntity.EATEN_ADD, itemId = id, listId = ""))
        }
    }

    private suspend fun pushEaten(api: MealieApi, localId: String) {
        val e = db.eaten().get(localId) ?: return
        val date = LocalDate.parse(e.date)
        // An earlier day's meal is dated noon that day; the message carries the exact day either way.
        val at = if (date == LocalDate.now()) java.time.OffsetDateTime.now()
        else date.atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toOffsetDateTime()
        val created = api.createTimelineEvent(
            JsonObject(
                mapOf(
                    "recipeId" to JsonPrimitive(e.recipeId),
                    "subject" to JsonPrimitive(EatenLog.SUBJECT),
                    // Not "comment": those are read as cooking notes.
                    "eventType" to JsonPrimitive("info"),
                    "eventMessage" to JsonPrimitive(EatenLog.message(Eaten(e.servings, e.meal, date))),
                    "timestamp" to JsonPrimitive(at.toString()),
                ),
            ),
        )
        val id = created.id ?: return
        if (db.eaten().get(localId) == null) {
            // Taken back while it was being sent.
            db.shopping().enqueue(PendingOpEntity(kind = PendingOpEntity.EATEN_DELETE, itemId = id, listId = ""))
        } else {
            db.eaten().delete(localId)
            db.eaten().insert(listOf(e.copy(id = id)))
        }
    }

    private suspend fun pullEaten(api: MealieApi, from: LocalDate) {
        val me = api.self().id
        val events = api.timelineEvents(
            // A day earlier than needed: the message, not the timestamp, has the day it counts for.
            queryFilter = "subject = \"${EatenLog.SUBJECT}\" AND userId = \"$me\" AND timestamp >= \"${from.minusDays(1)}\"",
            perPage = -1,
        ).items
        db.eaten().replaceSynced(
            events.mapNotNull { e ->
                val eaten = EatenLog.parse(e.eventMessage) ?: return@mapNotNull null
                EatenEntity(e.id ?: return@mapNotNull null, e.recipeId ?: return@mapNotNull null, eaten.date.toString(), eaten.meal, eaten.servings)
            },
        )
    }

    /** Removes a recipe locally right away and queues its deletion in Mealie for the next sync. */
    suspend fun deleteRecipe(slug: String, recipeId: String?) {
        db.recipes().delete(slug)
        db.shopping().deleteOpsFor(slug)
        recipeId?.let { db.shopping().deleteOpsFor(it) }
        db.shopping().enqueue(PendingOpEntity(kind = PendingOpEntity.DELETE_RECIPE, itemId = slug, listId = ""))
    }

    // ---- Meal plan edits (queued) ----
    // Shown at once and sent with the next sync, like shopping edits. Entries added
    // offline have a negative id until Mealie has them; edits to those just change the
    // local row, which the queued add sends as it is at sync time.

    /** Moves the given entries (a meal: main and sides) to another day and meal. */
    suspend fun moveMeal(entries: List<MealPlanEntity>, date: LocalDate, entryType: String) {
        val dao = db.mealPlan()
        for (e in entries) {
            dao.move(e.id, date.toString(), entryType)
            if (e.id >= 0) {
                db.shopping().enqueue(
                    PendingOpEntity(
                        kind = PendingOpEntity.MEAL_MOVE, itemId = e.id.toString(),
                        listId = MealieJson.encodeToString(MealMove(date.toString(), entryType)),
                    ),
                )
            }
        }
    }

    suspend fun removeMeal(entries: List<MealPlanEntity>) {
        for (e in entries) {
            db.mealPlan().delete(e.id)
            if (e.id < 0) db.shopping().deleteOpsFor(e.id.toString())
            else db.shopping().enqueue(PendingOpEntity(kind = PendingOpEntity.MEAL_DELETE, itemId = e.id.toString(), listId = ""))
        }
    }

    /** Two meals trade places, each going to the other's day and meal. The rest of both days stays. */
    suspend fun swapMeals(a: MealGroup, b: MealGroup) {
        for (e in a.entries) moveMeal(listOf(e), LocalDate.parse(b.date), a.typeAfterMove(e, b.entryType))
        for (e in b.entries) moveMeal(listOf(e), LocalDate.parse(a.date), b.typeAfterMove(e, a.entryType))
    }

    /** Swaps everything planned on two days, keeping each entry's meal. */
    suspend fun swapDays(a: LocalDate, b: LocalDate) {
        if (a == b) return
        val onA = db.mealPlan().onDate(a.toString())
        val onB = db.mealPlan().onDate(b.toString())
        for (e in onA) moveMeal(listOf(e), b, e.entryType)
        for (e in onB) moveMeal(listOf(e), a, e.entryType)
    }

    /** Plans recipes on a day, e.g. a main and its sides as dinner. */
    suspend fun addToPlan(date: LocalDate, entryType: String, recipes: List<RecipeEntity>) {
        for (r in recipes) {
            val id = -(1 + (UUID.randomUUID().mostSignificantBits ushr 33).toInt())
            db.mealPlan().insert(listOf(MealPlanEntity(id, date.toString(), entryType, null, null, r.id, r.slug, r.name)))
            db.shopping().enqueue(PendingOpEntity(kind = PendingOpEntity.MEAL_ADD, itemId = id.toString(), listId = ""))
        }
    }

    private suspend fun pushMealOp(api: MealieApi, op: PendingOpEntity) {
        val id = op.itemId.toIntOrNull() ?: return
        when (op.kind) {
            PendingOpEntity.MEAL_DELETE -> api.deleteMealPlan(id)
            PendingOpEntity.MEAL_MOVE -> {
                val move = MealieJson.decodeFromString<MealMove>(op.listId)
                val raw = api.mealPlanRaw(id)
                api.updateMealPlan(id, JsonObject(raw + mapOf("date" to JsonPrimitive(move.d), "entryType" to JsonPrimitive(move.t))))
            }
            PendingOpEntity.MEAL_ADD -> {
                val e = db.mealPlan().entry(id) ?: return
                val body = buildMap<String, kotlinx.serialization.json.JsonElement> {
                    put("date", JsonPrimitive(e.date))
                    put("entryType", JsonPrimitive(e.entryType))
                    put("title", JsonPrimitive(e.title.orEmpty()))
                    put("text", JsonPrimitive(e.text.orEmpty()))
                    e.recipeId?.let { put("recipeId", JsonPrimitive(it)) }
                }
                api.createMealPlan(JsonObject(body))
                db.mealPlan().delete(id) // the server copy arrives with the pull
            }
        }
    }

    // ---- Sync ----

    suspend fun sync(): SyncState = syncMutex.withLock {
        val api = apiProvider() ?: return SyncState.Idle
        _syncState.value = SyncState.Syncing
        val result = try {
            pushPending(api)
            pull(api)
            SyncState.Synced(System.currentTimeMillis())
        } catch (e: IOException) {
            SyncState.Offline(e.message ?: "Can't reach the server. Is the VPN on?")
        } catch (e: HttpException) {
            if (e.code() == 401) SyncState.Failed("Mealie rejected the API token. Check it in Settings.")
            else SyncState.Failed("Mealie returned HTTP ${e.code()}")
        }
        _syncState.value = result
        result
    }

    /** Opening a recipe fetches it fresh if we can; the cached copy is shown meanwhile. */
    suspend fun refreshRecipe(slug: String) {
        val api = apiProvider() ?: return
        // Don't overwrite an edit that hasn't reached Mealie yet.
        val id = db.recipes().get(slug)?.id
        if (id != null && db.shopping().pendingKindCount(id, PendingOpEntity.SAVE_RECIPE) > 0) return
        runCatching { cacheDetail(api, slug) }
    }

    /**
     * Uploads a new photo (JPEG bytes) for a recipe. Needs the server, so it is not
     * queued offline. Returns the new image version for cache-busting.
     */
    suspend fun uploadRecipeImage(slug: String, jpeg: ByteArray): String {
        val api = apiProvider() ?: throw IOException("Not connected to a server")
        val part = MultipartBody.Part.createFormData(
            "image", "photo.jpg", jpeg.toRequestBody("image/jpeg".toMediaType()),
        )
        val response = api.uploadRecipeImage(slug, part, "jpg".toRequestBody("text/plain".toMediaType()))
        runCatching { cacheDetail(api, slug) }
        return response.image ?: System.currentTimeMillis().toString()
    }

    // ---- Adding recipes (needs the server) ----

    /** Whether Mealie has an AI provider set up, and one for images. Off when it can't be read. */
    suspend fun aiStatus(): AiStatus {
        val api = apiProvider() ?: return AiStatus.Off
        return runCatching { AiStatus.from(api.groupSelf()) }.getOrDefault(AiStatus.Off)
    }

    /**
     * Imports a recipe page into Mealie and syncs it down; returns the new recipe's slug.
     * When Mealie's own reader can't find a recipe on the page and [aiFallback] is set, the
     * group's AI reads the page instead ([onStage] is told, so the UI can say so).
     */
    suspend fun importFromUrl(url: String, aiFallback: Boolean, onStage: (ImportStage) -> Unit = {}): String {
        val api = importApiProvider() ?: throw IOException("Not connected to a server")
        onStage(ImportStage.ReadingPage)
        val slug = try {
            api.createRecipeFromUrl(RecipeImport.urlBody(url)).use { RecipeImport.slugOf(it.string()) }
        } catch (e: HttpException) {
            if (!aiFallback || e.code() != 400) throw e
            onStage(ImportStage.AiReadingPage)
            api.createRecipeWithAi(listOf(MultipartBody.Part.createFormData("url", url)))
                .use { RecipeImport.slugOf(it.string()) }
        }
        onStage(ImportStage.Organizing)
        tidyImport(api, slug, url)
        sync()
        return slug
    }

    /** Has the group's AI write up a recipe from photos (JPEG bytes) of it; returns the slug. */
    suspend fun importFromPhotos(jpegs: List<ByteArray>, onStage: (ImportStage) -> Unit = {}): String {
        val api = importApiProvider() ?: throw IOException("Not connected to a server")
        val parts = jpegs.mapIndexed { i, bytes ->
            MultipartBody.Part.createFormData("images", "page-${i + 1}.jpg", bytes.toRequestBody("image/jpeg".toMediaType()))
        }
        val slug = api.createRecipeWithAi(parts).use { RecipeImport.slugOf(it.string()) }
        onStage(ImportStage.Organizing)
        tidyImport(api, slug, url = null)
        sync()
        return slug
    }

    /**
     * After an import: links the ingredient lines to Mealie foods (with Mealie's AI parser
     * when it has one), so they land in their aisles on a shopping list, and picks a chapter
     * and tags from the ones already in Mealie. Foods Mealie doesn't have yet are created, as
     * its own parse page does; they have no aisle until someone gives them one. Best effort:
     * the recipe is already saved, so a failure here leaves it as Mealie imported it.
     */
    private suspend fun tidyImport(api: MealieApi, slug: String, url: String?) {
        try {
            val ai = runCatching { AiStatus.from(api.groupSelf()).enabled }.getOrDefault(false)
            val raw = api.recipeRaw(slug)
            val lines = (raw["recipeIngredient"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
            val todo = lines.withIndex().mapNotNull { (i, line) -> AutoOrganize.lineText(line)?.let { i to it } }
            // Split combined lines ("salt and pepper, to taste") before parsing, matching the MCP.
            val pieces = FoodMatch.splitLines(todo.map { it.second })
            val results = parseTexts(api, pieces.map { it.text }, ai)
            val foods = Lookup({ api.foods().items }, { api.createFood(it) })
            val units = Lookup({ api.units().items }, { api.createUnit(it) })
            val replacements = mutableMapOf<Int, MutableList<JsonObject>>()
            var linked = false
            pieces.forEachIndexed { k, piece ->
                val (lineIndex, _) = todo[piece.fromIndex]
                val ing = results.getOrNull(k)?.get("ingredient") as? JsonObject
                val parsedFood = ing?.get("food") as? JsonObject
                val unitObj = ing?.get("unit") as? JsonObject
                val food = resolveValidatedFood(piece.text, parsedFood, ing?.string("note"), unitObj, foods)
                val unit = unitObj?.let { if (it.needsId()) units.resolve(it) else it }
                val bucket = replacements.getOrPut(lineIndex) { mutableListOf() }
                if (food != null) {
                    val base = if (bucket.isEmpty()) lines[lineIndex] else JsonObject(mapOf("referenceId" to JsonPrimitive(UUID.randomUUID().toString())))
                    bucket += AutoOrganize.mergeLine(base, parsedIngredient(ing, piece.text, food, unit), piece.text)
                    linked = true
                } else if (bucket.isNotEmpty() || pieces.count { it.fromIndex == piece.fromIndex } > 1) {
                    bucket += JsonObject(mapOf("note" to JsonPrimitive(piece.text), "originalText" to JsonPrimitive(piece.text)))
                    linked = true
                }
            }
            val newLines = lines.flatMapIndexed { i, orig -> replacements[i]?.takeIf { it.isNotEmpty() } ?: listOf(orig) }

            val site = url?.let { u ->
                runCatching { AutoOrganize.siteWords(api.testScrapeUrl(JsonObject(mapOf("url" to JsonPrimitive(u))))) }.getOrNull()
            }.orEmpty()
            fun organizers(key: String) = (raw[key] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
            val hadCats = organizers("recipeCategory")
            val hadTags = organizers("tags")
            val picked = AutoOrganize.pick(
                name = raw.string("name").orEmpty(),
                foods = newLines.mapNotNull { (it["food"] as? JsonObject)?.string("name") },
                site = site,
                categories = runCatching { api.categories().items }.getOrDefault(emptyList()),
                tags = runCatching { api.tags().items }.getOrDefault(emptyList()),
                hasCategory = hadCats.isNotEmpty(),
            )
            fun merged(had: List<JsonObject>, add: List<OrganizerDto>): JsonArray? {
                val ids = had.mapNotNull { it.string("id") }.toSet()
                val extra = add.filter { it.id !in ids }
                if (extra.isEmpty()) return null
                return JsonArray(
                    had + extra.map { JsonObject(mapOf("id" to JsonPrimitive(it.id), "name" to JsonPrimitive(it.name), "slug" to JsonPrimitive(it.slug))) },
                )
            }
            val body = buildMap<String, JsonElement> {
                if (linked) put("recipeIngredient", JsonArray(newLines))
                merged(hadCats, picked.categories)?.let { put("recipeCategory", it) }
                merged(hadTags, picked.tags)?.let { put("tags", it) }
            }
            if (body.isNotEmpty()) api.patchRecipeJson(slug, JsonObject(body))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            // left as imported; Mealie's parse page or the assistant can still sort it out
        }
    }

    /**
     * Mealie's ingredient parser over [texts]: its AI parser when the group has AI (it matches
     * foods by meaning, not just spelling), else its own. Empty when neither works.
     */
    private suspend fun parseTexts(api: MealieApi, texts: List<String>, ai: Boolean): List<JsonObject> {
        if (texts.isEmpty()) return emptyList()
        if (ai) {
            try {
                return api.parseIngredients(ParseIngredientsBody(texts, parser = "openai"))
            } catch (e: HttpException) {
                if (e.code() == 401) throw e
            } catch (e: IOException) {
                // a slow AI; Mealie's own parser is quick
            }
        }
        return try {
            api.parseIngredients(ParseIngredientsBody(texts))
        } catch (e: HttpException) {
            if (e.code() == 401) throw e
            emptyList()
        }
    }

    /** What the wand did: items now in an aisle, items linked to a food that has no aisle yet, and items Mealie had no food for. */
    data class AisleResult(val sorted: Int, val noAisle: Int, val unknown: Int)

    /**
     * The shopping list's magic wand: links hand-added items on [listIds] to the foods Mealie
     * already has, so they move into those foods' aisles. Items it has no food for stay as
     * typed; no foods are created. Needs the server.
     */
    suspend fun sortIntoAisles(listIds: List<String>): AisleResult {
        val api = importApiProvider() ?: throw IOException("Not connected to a server")
        sync() // sends items added offline first, so they get sorted too
        val ai = runCatching { AiStatus.from(api.groupSelf()).enabled }.getOrDefault(false)
        val items = listIds.flatMap { id -> (api.shoppingListRaw(id)["listItems"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>() }
            .filter(AutoOrganize::needsAisle)
        if (items.isEmpty()) return AisleResult(0, 0, 0)
        val results = parseTexts(api, items.map { AutoOrganize.itemText(it)!! }, ai)
        val foodList = api.foods().items
        val foods = foodList.associateBy { it.string("id") }
        var sorted = 0
        var noAisle = 0
        items.forEachIndexed { n, item ->
            val text = AutoOrganize.itemText(item)!!
            val ing = results.getOrNull(n)?.get("ingredient") as? JsonObject
            val note = ing?.string("note")
            val unit = ing?.get("unit") as? JsonObject
            val candidate = (ing?.get("food") as? JsonObject)?.string("id")?.let { foods[it] ?: (ing["food"] as JsonObject) }
            val food = when {
                candidate != null && FoodMatch.isGoodFoodMatch(text, candidate, note, unit) -> candidate
                else -> {
                    val core = FoodMatch.extractCoreFood(text, note, unit) ?: text
                    FoodMatch.findMatchingFood(core, foodList)
                }
            } ?: return@forEachIndexed
            val updated = AutoOrganize.linkedItem(item, ing ?: JsonObject(emptyMap()), food)
            api.updateShoppingItem(item.string("id")!!, updated)
            if (updated.string("labelId") != null) sorted++ else noAisle++
        }
        sync()
        return AisleResult(sorted, noAisle, items.size - sorted - noAisle)
    }

    /** Mealie's store sections (labels), sorted A to Z. Needs the server. */
    suspend fun storeSections(): List<LabelDto> {
        val api = apiProvider() ?: throw IOException("Not connected to a server")
        return api.labels().items.sortedBy { it.name.lowercase() }
    }

    /**
     * Moves one shopping list item into [label] (store section), and when [rememberForFood]
     * is set and the item is linked to a Mealie food, updates that food's label too so
     * future lists sort it automatically. Needs the server.
     */
    suspend fun assignItemAisle(itemId: String, label: LabelDto, rememberForFood: Boolean = true) {
        val api = apiProvider() ?: throw IOException("Not connected to a server")
        sync()
        val entity = db.shopping().item(itemId) ?: error("Item not found")
        val raw = entity.rawJson?.let { MealieJson.parseToJsonElement(it).jsonObject }
            ?: error("Sync the item first before assigning an aisle")
        val updated = raw.toMutableMap()
        updated.remove("label")
        updated["labelId"] = JsonPrimitive(label.id)
        api.updateShoppingItem(itemId, JsonObject(updated))
        if (rememberForFood) {
            val foodId = raw.string("foodId") ?: (raw["food"] as? JsonObject)?.string("id")
            if (foodId != null) {
                runCatching {
                    val food = api.foodRaw(foodId)
                    api.updateFood(foodId, JsonObject(food + ("labelId" to JsonPrimitive(label.id))))
                }
            }
        }
        sync()
    }

    private suspend fun cacheDetail(api: MealieApi, slug: String) {
        val detail = api.recipe(slug)
        val events = runCatching {
            api.timelineEvents(queryFilter = "recipeId=\"${detail.id}\" AND subject <> \"${EatenLog.SUBJECT}\"").items
                .filter { !it.eventMessage.isNullOrBlank() }
        }.getOrDefault(emptyList())
        db.recipes().setDetail(slug, MealieJson.encodeToString(detail.copy(timeline = events)))
    }

    private suspend fun pushPending(api: MealieApi) {
        val dao = db.shopping()
        // One at a time from the front of the queue: a pushed edit can rewrite the ones
        // after it (a renamed recipe gets a new slug).
        while (true) {
            val op = dao.firstPendingOp() ?: break
            val item = dao.item(op.itemId)
            try {
                when {
                    op.kind == PendingOpEntity.LAST_MADE -> api.setLastMade(op.itemId, LastMadeBody(op.listId))
                    op.kind == PendingOpEntity.DELETE_RECIPE -> api.deleteRecipe(op.itemId)
                    op.kind == PendingOpEntity.COOK_NOTES -> pushCookNotes(api, op.itemId, op.listId)
                    op.kind == PendingOpEntity.EATEN_ADD -> pushEaten(api, op.itemId)
                    op.kind == PendingOpEntity.EATEN_DELETE -> api.deleteTimelineEvent(op.itemId)
                    op.kind == PendingOpEntity.DELETE_ITEM -> api.deleteShoppingItem(op.itemId)
                    op.kind == PendingOpEntity.SET_ORGANIZERS -> pushOrganizers(api, op.itemId, op.listId)
                    op.kind == PendingOpEntity.SAVE_RECIPE -> pushRecipe(api, op.listId)
                    op.kind == PendingOpEntity.ADD_RECIPE_TO_LIST -> pushListAddition(api, op.itemId, op.listId)
                    op.kind in MEAL_OPS -> pushMealOp(api, op)
                    item == null -> Unit
                    op.kind == PendingOpEntity.CREATE -> {
                        api.createShoppingItem(
                            NewShoppingItem(shoppingListId = op.listId, note = item.note ?: item.text, checked = item.checked),
                        )
                        dao.deleteItem(item.id) // the server copy arrives with the pull
                    }
                    (op.kind == PendingOpEntity.SET_CHECKED || op.kind == PendingOpEntity.UPDATE_ITEM) && item.rawJson != null -> {
                        // The local copy holds every unsent change (tick, amount), so either op sends it whole.
                        val raw = MealieJson.parseToJsonElement(item.rawJson).jsonObject
                        val updated = raw.withChecked(item.checked)
                        api.updateShoppingItem(item.id, updated)
                        dao.upsertItem(item.copy(rawJson = updated.toString()))
                    }
                }
            } catch (e: HttpException) {
                // 4xx other than auth means this edit can never succeed (e.g. the item was
                // deleted on the server). Drop it rather than block the queue forever.
                if (e.code() == 401 || e.code() >= 500) throw e
                dropped(api, op)
            }
            dao.deleteOp(op.opId)
            if (item != null && dao.pendingCountFor(item.id) == 0) dao.clearPending(item.id)
        }
    }

    private suspend fun pushCookNotes(api: MealieApi, recipeId: String, payload: String) {
        val note = MealieJson.decodeFromString<TimelineNote>(payload)
        api.createTimelineEvent(
            JsonObject(
                mapOf(
                    "recipeId" to JsonPrimitive(recipeId),
                    "subject" to JsonPrimitive(CookNotes.SUBJECT),
                    "eventType" to JsonPrimitive("comment"),
                    "eventMessage" to JsonPrimitive(note.message),
                    "timestamp" to JsonPrimitive(note.timestamp),
                ),
            ),
        )
    }

    /** Undoes what a dropped edit showed locally, so the app matches Mealie again. */
    private suspend fun dropped(api: MealieApi, op: PendingOpEntity) {
        when (op.kind) {
            PendingOpEntity.SAVE_RECIPE -> {
                val id = MealieJson.decodeFromString<RecipeChange>(op.listId).recipeId
                db.recipes().byId(id)?.let { runCatching { cacheDetail(api, it.slug) } }
            }
            PendingOpEntity.ADD_RECIPE_TO_LIST ->
                MealieJson.decodeFromString<ListAddition>(op.listId).local.forEach { db.shopping().deleteItem(it) }
            PendingOpEntity.EATEN_ADD -> db.eaten().delete(op.itemId)
        }
    }

    private suspend fun pull(api: MealieApi) {
        // Recipes (summaries; details are cached on demand and for planned meals)
        val recipes = api.recipes().items.map {
            RecipeEntity(
                it.id, it.slug, it.name, it.description, it.totalTime, it.recipeYield, detailJson = null,
                categories = it.recipeCategory.mapNotNull { c -> c.name }.joinToString("\n"),
                tags = it.tags.mapNotNull { t -> t.name }.joinToString("\n"),
                rating = it.rating, lastMade = it.lastMade, dateAdded = it.dateAdded,
            )
        }
        db.recipes().replaceSummaries(recipes)

        // Shopping lists
        val summaries = api.shoppingLists().items
        val lists = mutableListOf<ShoppingListEntity>()
        val items = mutableMapOf<String, List<ShoppingItemEntity>>()
        for (summary in summaries) {
            val list = api.shoppingList(summary.id)
            val order = list.labelSettings.associate { it.labelId to it.position }
            val recipeNames = list.recipeReferences.mapNotNull { ref -> ref.recipe?.name?.let { ref.recipeId to it } }.toMap()
            lists += ShoppingListEntity(
                id = list.id,
                name = list.name ?: "Shopping list",
                labelOrderJson = MealieJson.encodeToString(order),
                recipeNamesJson = MealieJson.encodeToString(recipeNames),
            )
            items[list.id] = list.listItems.mapNotNull { it.toEntity(list.id) }
        }
        db.shopping().replaceFromServer(lists, items)

        // Meal plan: last week through the next three weeks
        val today = LocalDate.now()
        val plan = api.mealPlans(today.minusDays(7).toString(), today.plusDays(21).toString()).items
        db.mealPlan().replace(
            plan.map {
                MealPlanEntity(
                    id = it.id, date = it.date, entryType = it.entryType, title = it.title, text = it.text,
                    recipeId = it.recipeId, recipeSlug = it.recipe?.slug, recipeName = it.recipe?.name,
                )
            },
        )

        pullEaten(api, today.minusDays(7))

        // Pre-cache upcoming planned recipes so they open offline in the store or kitchen.
        val cached = db.recipes().all().filter { it.detailJson != null }.map { it.slug }.toSet()
        plan.filter { it.date >= today.toString() }
            .mapNotNull { it.recipe?.slug }
            .distinct()
            .filterNot { it in cached }
            .forEach { slug -> runCatching { cacheDetail(api, slug) } }
    }

    private fun JsonObject.toEntity(listId: String): ShoppingItemEntity? {
        val dto = runCatching { MealieJson.decodeFromJsonElement<ShoppingItemDto>(this) }.getOrNull() ?: return null
        val label = dto.label ?: dto.food?.label
        return ShoppingItemEntity(
            id = dto.id,
            listId = listId,
            text = itemText(dto.display, dto.note, dto.food?.name, dto.quantity),
            note = dto.note,
            checked = dto.checked,
            position = dto.position,
            labelId = label?.id,
            labelName = label?.name,
            labelColor = label?.color,
            rawJson = this.toString(),
            pending = false,
            recipeIds = dto.recipeReferences.mapNotNull { it.recipeId }.distinct().joinToString(","),
        )
    }
}

/** A queued "add recipe to shopping list": which lines (by reference id, else index), how scaled, and the local stand-in rows. */
@kotlinx.serialization.Serializable
private data class ListAddition(
    val list: String,
    val scale: Double,
    val refs: List<String>,
    val indexes: List<Int>,
    val local: List<String>,
)
private val MEAL_OPS = setOf(PendingOpEntity.MEAL_MOVE, PendingOpEntity.MEAL_DELETE, PendingOpEntity.MEAL_ADD)

/** A queued meal plan move: date and meal. */
@kotlinx.serialization.Serializable
private data class MealMove(val d: String, val t: String)

/** A queued category/tag change, by name. Short keys keep the queue row small. */
@kotlinx.serialization.Serializable
private data class OrganizerChange(val c: List<String>, val t: List<String>)

/** Queued cook notes: when they were saved and the timeline message. */
@kotlinx.serialization.Serializable
private data class TimelineNote(val timestamp: String, val message: String)
