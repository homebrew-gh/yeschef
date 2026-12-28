package app.yeschef.screens

import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.yeschef.data.ShoppingRow
import app.yeschef.data.cook.ActiveCookSession
import app.yeschef.data.cook.CookTimer
import app.yeschef.data.cook.Densities
import app.yeschef.data.cook.KitchenUnit
import app.yeschef.data.local.EatenEntity
import app.yeschef.data.local.MealPlanEntity
import app.yeschef.data.local.RecipeEntity
import app.yeschef.data.remote.IngredientDto
import app.yeschef.data.remote.RecipeDetailDto
import app.yeschef.data.remote.StepDto
import app.yeschef.ui.cook.TimerTrayContent
import app.yeschef.ui.cook.UnitConverterContent
import app.yeschef.ui.cook.KitchenReferenceContent
import app.yeschef.data.cook.RefTopic
import app.yeschef.ui.mealplan.AddSideToMealContent
import app.yeschef.ui.mealplan.AddToPlanContent
import app.yeschef.ui.mealplan.EatenContent
import app.yeschef.ui.mealplan.EatenDish
import app.yeschef.ui.mealplan.MealPlanContent
import app.yeschef.ui.mealplan.MoveMealContent
import app.yeschef.ui.mealplan.SwapDayContent
import app.yeschef.ui.mealplan.SwapMealContent
import app.yeschef.data.groupMeals
import app.yeschef.data.mainsAndSides
import app.yeschef.ui.recipes.RecipeDetailContent
import app.yeschef.ui.recipes.RecipeGrid
import app.yeschef.ui.recipes.RecipeInProgressBar
import app.yeschef.ui.setup.SetupForm
import app.yeschef.ui.shopping.ShoppingContent
import app.yeschef.ui.shopping.HaveSomeContent
import app.yeschef.data.ItemAmount
import app.yeschef.ui.theme.YesChefTheme
import kotlinx.serialization.json.JsonPrimitive
import app.yeschef.data.ThemeMode
import app.yeschef.ui.settings.ThemePicker
import androidx.compose.foundation.layout.padding
import app.yeschef.data.Cookbook
import app.yeschef.ui.recipes.TagEditorContent
import app.yeschef.ui.recipes.RecipeEditorContent
import app.yeschef.ui.recipes.AddToListContent
import app.yeschef.ui.recipes.AddRecipeContent
import app.yeschef.data.AiStatus
import app.yeschef.data.RecipeDraft
import app.yeschef.data.cook.buildMealTimeline
import app.yeschef.ui.cook.CookMealContent
import app.yeschef.ui.cook.MealRecipeView
import app.yeschef.ui.cook.mealInputs
import app.yeschef.ui.recipes.SidePickerContent
import app.yeschef.ui.recipes.CookNotesReviewContent
import app.yeschef.data.cook.CookNote
import app.yeschef.ui.theme.RecipeTagColors
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

/**
 * Renders the main screens with sample data. CI records these images into
 * app/src/test/snapshots/images so the look can be reviewed on the pull request.
 */
class ScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6, maxPercentDifference = 0.5)

    @Test fun shopping() = phone(tab = 0) { Shopping() }

    @Test fun shoppingDark() = phone(tab = 0, dark = true) { Shopping() }

    /** Scrolled to the bottom: the opened cart with Uncheck all and Clear cart. */
    @Test fun shoppingCart() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(screenHeight = 4200))
        phone(tab = 0) { Shopping(showChecked = true) }
    }

    @Test fun shoppingWithTimers() = phone(tab = 0) {
        Column {
            Box(Modifier.weight(1f)) { Shopping() }
            TimerTrayContent(Sample.timers, now = Sample.NOW)
        }
    }

    /** Switched to Shopping mid-cook: the return bar stays pinned above the timers. */
    @Test fun shoppingWhileCooking() = phone(tab = 0) {
        Column {
            Box(Modifier.weight(1f)) { Shopping() }
            RecipeInProgressBar(
                session = ActiveCookSession(
                    slug = "classic-lasagna",
                    name = "Classic lasagna",
                    completedSteps = setOf(0, 1),
                    stepIndex = 2,
                    totalSteps = 4,
                ),
                onReturn = {},
                onStop = {},
            )
            TimerTrayContent(Sample.timers.take(1), now = Sample.NOW)
        }
    }

    /** Shopping Day: Weekly groceries and Household merged, each item tagged with its list. */
    @Test fun shoppingDay() = phone(tab = 0) { ShoppingDay() }

    @Test fun recipes() = phone(tab = 1) { RecipeGrid(Sample.recipes, null, null, {}, actions = { SyncIcon() }, today = Sample.today, onAdd = {}) }

    @Test fun recipesSides() = phone(tab = 1) {
        RecipeGrid(Sample.recipes, null, null, {}, actions = { SyncIcon() }, today = Sample.today, initialChapter = "Sides")
    }

    @Test fun recipesMainsSeafood() = phone(tab = 1, dark = true) {
        RecipeGrid(Sample.recipes, null, null, {}, actions = { SyncIcon() }, today = Sample.today, initialChapter = "Mains", initialProtein = "Seafood")
    }

    /** First shake on the Cookbook: pick a chapter, then shake again to roll. */
    @Test fun dicePicker() = phone(tab = 1) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).padding(24.dp), contentAlignment = Alignment.Center) {
            app.yeschef.ui.recipes.DicePickerCard(
                choices = listOf("Mains" to 3, "Sides" to 3, "Breakfast" to 1, "Baking" to 1, null to 9),
                selected = "Mains",
                shakeHint = true,
                onSelect = {},
                onRoll = {},
                onDismiss = {},
            )
        }
    }

    /** Where the dice lands: the recipe card that pops up over the cookbook. */
    @Test fun diceRoll() = phone(tab = 1) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).padding(24.dp), contentAlignment = Alignment.Center) {
            app.yeschef.ui.recipes.RolledCard(Sample.recipes.first(), null, Sample.today, onOpen = {}, onRollAgain = {}, onChangeChapter = {})
        }
    }

    /** The "Let's cook!" scenes that play as cook mode starts, caught mid-move. */
    @Test fun cookIntroWok() = cookIntro("wok", 0.25f)
    @Test fun cookIntroChop() = cookIntro("chop", 0.45f)
    @Test fun cookIntroSteam() = cookIntro("steam", 0.5f)

    private fun cookIntro(name: String, progress: Float) = phone(tab = 1) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
            app.yeschef.ui.cook.CookIntroCard(app.yeschef.ui.cook.CookIntros.named(name), progress)
        }
    }

    @Test fun recipeDetail() = phone(tab = 1) { Detail(cookMode = false) }

    @Test fun recipeCookMode() = phone(tab = 1, dark = true) { Detail(cookMode = true) }

    /** The whole cook-mode page, so the ingredients under each step and the timer labels show. */
    @Test fun recipeCookModeFull() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(screenHeight = 5600))
        phone(tab = 1) {
            Column {
                Box(Modifier.weight(1f)) { Detail(cookMode = true) }
                TimerTrayContent(Sample.timers, now = Sample.NOW)
            }
        }
    }

    /** Lasagna scaled from 8 to 12 servings, with the nutrition summary below the ingredients. */
    @Test fun recipeScaled() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(screenHeight = 3600))
        phone(tab = 1) { Detail(cookMode = false, servings = 12.0) }
    }

    /** The recipe editor, scrolled out in full: times, ingredient lines and steps. */
    @Test fun recipeEditor() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(screenHeight = 4400))
        paparazzi.snapshot {
            YesChefTheme {
                RecipeEditorContent(
                    draft = RecipeDraft.of(Sample.lasagna),
                    onChange = {}, onSave = {}, onCancel = {},
                )
            }
        }
    }

    /** Add to grocery list: pick the list and servings, untick what you have. */
    @Test fun addToList() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(screenHeight = 3000))
        paparazzi.snapshot {
            YesChefTheme {
                Box(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow).padding(top = 16.dp)) {
                    val lines = Sample.lasagna.recipeIngredient.withIndex()
                        .filterNot { app.yeschef.data.isHeadingOnly(it.value) }
                        .map { it.index to app.yeschef.data.ingredientLineText(it.value) }
                    AddToListContent(
                        recipeName = Sample.lasagna.name,
                        lines = lines,
                        baseServings = app.yeschef.data.cook.baseServings(Sample.lasagna.recipeServings, Sample.lasagna.recipeYield),
                        lists = listOf("1" to "Weekly groceries", "2" to "Costco", "3" to "Weekly meals"),
                        initialListId = "2",
                        initialServings = 12.0,
                        initialSkip = setOf(lines[1].first, lines.last().first),
                        onAdd = { _, _, _ -> }, onCreateList = { null }, onCancel = {},
                    )
                }
            }
        }
    }

    @Test fun tabletCookMode() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_C.copy(screenHeight = 3200))
        paparazzi.snapshot {
            YesChefTheme {
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    Box(Modifier.weight(1f)) { Detail(cookMode = true, withBack = false) }
                    TimerTrayContent(Sample.timers, now = Sample.NOW)
                }
            }
        }
    }

    /** Range timer ringing at its lower bound + running range timer with an upcoming foil checkpoint. */
    @Test fun timerTrayRangeAndCheckpoint() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(screenHeight = 1400))
        paparazzi.snapshot {
            YesChefTheme {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.BottomCenter) {
                    TimerTrayContent(
                        list = listOf(
                            CookTimer(
                                id = 10,
                                label = "Step 4 · Bake the lasagna",
                                durationMs = 40 * 60_000L,
                                endAt = null,
                                done = true,
                                recipeName = "Classic lasagna",
                                maxDurationMs = 48 * 60_000L,
                            ),
                            CookTimer(
                                id = 11,
                                label = "Step 3 · Bake banana bread",
                                durationMs = 40 * 60_000L,
                                endAt = Sample.NOW + 32 * 60_000L,
                                recipeName = "Banana bread",
                                maxDurationMs = 48 * 60_000L,
                                checkpointLabel = "Cover with foil",
                                checkpointAt = Sample.NOW + 17 * 60_000L,
                            ),
                        ),
                        now = Sample.NOW,
                    )
                }
            }
        }
    }

    @Test fun mealPlan() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(screenHeight = 3000))
        phone(tab = 2) {
            MealPlanContent(
                Sample.mealPlan, Sample.today, null, {}, actions = { SyncIcon() },
                sideSlugs = setOf("jasmine-rice", "roasted-broccoli", "yogurt-dill-sauce", "garlic-green-beans"),
                recipeMinutes = mapOf("banana-bread" to 70L, "lasagna" to 75L, "garlic-green-beans" to 15L, "lemon-garlic-chicken" to 45L),
                onCookRecipe = { _, _ -> },
                onEditMeal = {}, onAddSide = {}, onRemoveMeal = {}, onSwapDay = {}, onAddToDay = {},
                eaten = Sample.eaten, onLogEaten = {}, onSwapMeal = {}, onMakeToday = { _, _ -> },
            )
        }
    }

    /** Meal plan on a tablet: centered editorial column so cards stay well-proportioned. */
    @Test fun tabletMealPlan() = tablet {
        MealPlanContent(
            Sample.mealPlan, Sample.today, null, {}, actions = { SyncIcon() },
            sideSlugs = setOf("jasmine-rice", "roasted-broccoli", "yogurt-dill-sauce", "garlic-green-beans"),
            recipeMinutes = mapOf("banana-bread" to 70L, "lasagna" to 75L, "garlic-green-beans" to 15L, "lemon-garlic-chicken" to 45L),
            onCookRecipe = { _, _ -> },
            onEditMeal = {}, onAddSide = {}, onRemoveMeal = {}, onSwapDay = {}, onAddToDay = {},
        )
    }

    /** The past week opened: yesterday's dinner that didn't get made, with "Make it today". */
    @Test fun mealPlanEarlier() {
        phone(tab = 2) {
            MealPlanContent(
                Sample.earlierMeals + Sample.mealPlan, Sample.today, null, {}, actions = { SyncIcon() },
                sideSlugs = setOf("jasmine-rice", "roasted-broccoli", "yogurt-dill-sauce", "garlic-green-beans"),
                onEditMeal = {}, onSwapDay = {}, onAddToDay = {}, onMakeToday = { _, _ -> }, onLogEaten = {},
                showEarlierAtStart = true,
            )
        }
    }

    /** Long-press a meal: move the whole meal to another day or meal, or remove it. */
    @Test fun moveMealSheet() = sheet {
        MoveMealContent(
            title = "Lemon-garlic chicken dinner", recipeCount = 4, date = Sample.today.plusDays(1), entryType = "dinner",
            today = Sample.today, onMove = { _, _ -> }, onRemove = {}, onCancel = {},
        )
    }

    /** Leaving cook mode with spoken notes: review them, then save to the recipe's timeline. */
    @Test fun cookNotesReview() = sheet {
        CookNotesReviewContent(
            recipeName = Sample.lasagna.name,
            notes = listOf(
                CookNote(at = 1, text = "Used half sausage, half beef"),
                CookNote(at = 2, text = "Sauce needed 10 more minutes to thicken", step = 1, stepLabel = "Brown the beef and onion in a large pan"),
                CookNote(at = 3, text = "Top was getting dark, covered it with foil after 15 minutes", step = 4, stepLabel = "Bake covered at 375°F"),
            ),
            clock = { listOf("", "5:48 PM", "6:05 PM", "7:12 PM")[it.toInt()] },
            markCooked = true,
            onMarkCooked = {}, onEdit = {}, onDelete = {}, onAdd = {}, onSave = {}, onKeep = {},
        )
    }

    /** The cookbook's + button, with Mealie's AI set up for images. */
    @Test fun addRecipeSheet() = sheet {
        AddRecipeContent(
            url = "https://www.example.com/recipes/white-chicken-chili", onUrlChange = {},
            ai = AiStatus(enabled = true, images = true), stage = null, error = null,
            onImportLink = {}, onTakePhoto = {}, onPickPhotos = {}, onCancel = {},
        )
    }

    /** Without AI in Mealie: links only, and a note on how to get photos. */
    @Test fun addRecipeSheetNoAi() = sheet {
        AddRecipeContent(
            url = "", onUrlChange = {}, ai = AiStatus.Off, stage = null, error = null,
            onImportLink = {}, onTakePhoto = {}, onPickPhotos = {}, onCancel = {},
        )
    }

    /** Long-press a shopping item: the list wants 3 bell peppers, you have 2, so buy 1. */
    @Test fun haveSomeSheet() = sheet {
        HaveSomeContent(
            itemText = "3 red bell peppers", amount = ItemAmount(3.0, inNote = false),
            onSave = {}, onMoveAisle = {}, onCancel = {}, initialNeed = 1.0,
        )
    }

    /** "I ate this" on a dinner: servings of each dish, 0 for one you skipped. */
    @Test fun eatenSheet() = sheet {
        EatenContent(
            title = "Classic lasagna dinner", whenText = "today",
            dishes = listOf(EatenDish("r3", "Classic lasagna", 1.5), EatenDish("r7", "Garlic green beans", 0.0)),
            onSave = {}, onCancel = {},
        )
    }

    /** "Swap with another meal" on tonight's dinner. */
    @Test fun swapMealSheet() = sheet {
        val meals = groupMeals(Sample.mealPlan).map { m ->
            m.mainsAndSides { it in setOf("jasmine-rice", "roasted-broccoli", "yogurt-dill-sauce") }.let { (mains, sides) -> m.copy(entries = mains + sides) }
        }
        val dinner = meals.first { it.entryType == "dinner" }
        SwapMealContent(dinner, meals - dinner, Sample.today, {}, {})
    }

    @Test fun swapDaySheet() = sheet { SwapDayContent(Sample.today.plusDays(1), Sample.today, {}, {}) }

    @Test fun addToPlanSheet() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(screenHeight = 2600))
        sheet {
            AddToPlanContent(Sample.recipes, Sample.today, Sample.today.plusDays(2), { _, _, _ -> }, {}, initialPicked = listOf("miso-glazed-salmon", "herb-rice-pilaf"))
        }
    }

    @Test fun addSideToMealSheet() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(screenHeight = 2400))
        sheet {
            AddSideToMealContent(
                mealTitle = "Classic lasagna dinner",
                recipes = Sample.recipes,
                existingSlugs = setOf("classic-lasagna", "garlic-green-beans"),
                onAdd = {},
                onCancel = {},
                initialPicked = listOf("herb-rice-pilaf"),
            )
        }
    }

    /** Cook mode's unit converter: 2 cups of flour in every other unit. */
    @Test fun unitConverter() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(screenHeight = 2600))
        sheet {
            UnitConverterContent(
                amount = "2", onAmount = {}, from = KitchenUnit.CUP, onFrom = {},
                density = Densities.first { it.name == "All-purpose flour" }, onDensity = {},
            )
        }
    }

    @Test fun kitchenReference() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(screenHeight = 3000))
        sheet { KitchenReferenceContent(RefTopic.TEMPS, onTopic = {}, wide = false) }
    }

    @Test fun tabletKitchenReference() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_C.copy(screenHeight = 2400))
        sheet { KitchenReferenceContent(RefTopic.SWAPS, onTopic = {}, wide = true) }
    }

    private fun sheet(content: @Composable () -> Unit) = paparazzi.snapshot {
        YesChefTheme {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.3f))) {
                Box(
                    Modifier.align(androidx.compose.ui.Alignment.BottomCenter)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.extraLarge)
                        .padding(top = 24.dp, bottom = 8.dp),
                ) { content() }
            }
        }
    }

    @Test fun tagEditor() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(screenHeight = 2800))
        paparazzi.snapshot {
            YesChefTheme {
                Box(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow).padding(top = 16.dp)) {
                    TagEditorContent(
                        selection = Cookbook.TagSelection("Mains", setOf("Beef"), setOf("Make ahead", "Sunday dinner")),
                        chapters = Cookbook.chapterChoices(Sample.recipes),
                        tags = Cookbook.tagChoices(Sample.recipes),
                        onChange = {}, onSave = {}, onCancel = {},
                    )
                }
            }
        }
    }

    @Test fun themePicker() = paparazzi.snapshot {
        YesChefTheme {
            Box(Modifier.background(MaterialTheme.colorScheme.background).padding(16.dp)) {
                ThemePicker(ThemeMode.System) {}
            }
        }
    }

    @Test fun setup() = paparazzi.snapshot {
        YesChefTheme {
            SetupForm("https://mealie.home.lan", {}, "", {}, false, {}, "", {}, "", {}, busy = false, error = null, onConnect = {})
        }
    }

    /** A slow-cooker dinner with two sides on one timeline, under way: the current step is marked. */
    @Test fun mealTimeline() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(screenHeight = 4400))
        phone(tab = 2) { Meal(started = true, now = Sample.at(17, 52)) }
    }

    /** A meal under way, paused: Resume and Stop. */
    @Test fun mealPaused() = phone(tab = 2) { Meal(started = true, now = Sample.at(17, 52), paused = true) }

    /** Tapping a dish at the top opens its ingredients. */
    @Test fun mealDishIngredients() = phone(tab = 2) { Meal(started = false, now = Sample.at(9, 0), openFirst = true) }

    /** The same meal on the tablet, planned in the morning before starting. */
    @Test fun tabletMealTimeline() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_C.copy(screenHeight = 3000))
        paparazzi.snapshot {
            YesChefTheme {
                Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    NavigationRail {
                        tabs.forEachIndexed { i, (label, icon) ->
                            NavigationRailItem(selected = i == 2, onClick = {}, icon = { Icon(icon, null) }, label = { Text(label) })
                        }
                    }
                    Box(Modifier.weight(1f)) { Meal(started = false, now = Sample.at(9, 0)) }
                }
            }
        }
    }

    @Test fun sidePicker() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(screenHeight = 2400))
        paparazzi.snapshot {
            YesChefTheme {
                Box(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow).padding(top = 16.dp)) {
                    SidePickerContent(Sample.recipes.filter { it.id != "r3" }, {}, {}, initialPicked = listOf("garlic-green-beans"))
                }
            }
        }
    }

    /** Tablet: the whole cookbook full width, in chapter sections. */
    @Test fun tabletRecipes() = tablet { RecipeGrid(Sample.recipes, null, null, {}, actions = { SyncIcon() }, today = Sample.today, onAdd = {}) }

    /** Tablet: a recipe opened full screen, with a back arrow. */
    @Test fun tabletRecipeDetail() = tablet { Detail(cookMode = false) }

    private fun tablet(content: @Composable () -> Unit) {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_C)
        paparazzi.snapshot {
            YesChefTheme {
                Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    NavigationRail {
                        tabs.forEachIndexed { i, (label, icon) ->
                            NavigationRailItem(selected = i == 1, onClick = {}, icon = { Icon(icon, null) }, label = { Text(label) })
                        }
                    }
                    Box(Modifier.weight(1f)) { content() }
                }
            }
        }
    }

    private fun phone(tab: Int, dark: Boolean = false, content: @Composable () -> Unit) = paparazzi.snapshot {
        YesChefTheme(darkTheme = dark) {
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                Box(Modifier.weight(1f)) { content() }
                NavigationBar {
                    tabs.forEachIndexed { i, (label, icon) ->
                        NavigationBarItem(selected = i == tab, onClick = {}, icon = { Icon(icon, null) }, label = { Text(label) })
                    }
                }
            }
        }
    }

    private val tabs = listOf(
        "Shopping" to Icons.Filled.ShoppingCart,
        "Recipes" to Icons.Filled.Restaurant,
        "Meal plan" to Icons.Filled.CalendarMonth,
        "Settings" to Icons.Filled.Settings,
    )
}

@Composable
private fun SyncIcon() {
    IconButton(onClick = {}) { Icon(Icons.Filled.CloudDone, "Synced") }
}

@Composable
private fun Shopping(showChecked: Boolean = false) = ShoppingContent(
    title = "Weekly groceries",
    lists = listOf("1" to "Weekly groceries", "2" to "Costco"),
    onPickList = {},
    hasList = true,
    rows = Sample.shopping,
    labelOrder = mapOf("produce" to 0, "dairy" to 1, "bakery" to 2, "meat" to 3, "pantry" to 4),
    recipeNames = Sample.listRecipes,
    emptyMessage = "",
    refreshing = false,
    onRefresh = {},
    onToggle = {},
    onAdd = {},
    actions = { SyncIcon() },
    initialShowChecked = showChecked,
)

@Composable
private fun ShoppingDay() = ShoppingContent(
    title = "Shopping Day",
    lists = listOf("1" to "Weekly groceries", "2" to "Costco", "3" to "Household"),
    onPickList = {},
    hasList = true,
    rows = Sample.shoppingDay,
    labelOrder = mapOf("produce" to 0, "dairy" to 1, "bakery" to 2, "meat" to 3, "pantry" to 4),
    recipeNames = Sample.listRecipes,
    emptyMessage = "",
    refreshing = false,
    onRefresh = {},
    onToggle = {},
    onAdd = {},
    actions = { SyncIcon() },
    shoppingDay = listOf("1" to "Weekly groceries", "3" to "Household"),
    addToId = "3",
)

@Composable
private fun Detail(cookMode: Boolean, withBack: Boolean = true, servings: Double? = null) = RecipeDetailContent(
    title = Sample.lasagna.name,
    detail = Sample.lasagna,
    notLoadedMessage = "",
    serverUrl = null,
    cookMode = cookMode,
    onStartCooking = {},
    onFinishCooking = {},
    onBack = if (withBack) ({}) else null,
    lastCooked = "Cooked 7 weeks ago",
    tagLine = listOf("Mains", "Beef", "Make ahead"),
    onEditTags = {},
    onEdit = {},
    onAddToList = {},
    onShare = { _, _ -> },
    onCookWithSides = {},
    initialServings = servings,
    onCustomTimer = {},
    onStartTimer = { _, _ -> },
    onTakePhoto = {},
    onPickPhoto = {},
    noteCount = if (cookMode) 2 else 0,
    onAddNote = { },
    onReviewNotes = if (cookMode) ({}) else null,
)

@Composable
private fun Meal(started: Boolean, now: Long, openFirst: Boolean = false, paused: Boolean = false) {
    val views = Sample.mealRecipes.mapIndexed { i, d -> MealRecipeView(d.slug, d.name, d, RecipeTagColors[i]) }
    CookMealContent(
        title = "Pulled pork dinner",
        recipes = views,
        cookable = views,
        timeline = buildMealTimeline(mealInputs(views)),
        readyAt = Sample.at(18, 30),
        now = now,
        started = started,
        nextReminder = if (started && !paused) "6:00 PM · Crispy smashed potatoes, step 2" else null,
        paused = paused,
        keepScreenOn = started,
        onToggleScreen = {},
        onStartNowMode = {},
        onPickTime = {},
        onUseEarliest = {},
        onStart = {},
        onFinish = {},
        onBack = {},
        onStartTimer = { _, _, _ -> },
        zone = Sample.zone,
        openDishes = if (openFirst) setOf(views.first().slug) else emptySet(),
        noteCount = if (started) 1 else 0,
        onAddNote = {},
        onReviewNotes = if (started) ({}) else null,
    )
}

private object Sample {
    val zone: ZoneId = ZoneId.of("America/New_York")
    fun at(hour: Int, minute: Int): Long = ZonedDateTime.of(2026, 11, 23, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    val mealRecipes = listOf(
        RecipeDetailDto(
            id = "r10", slug = "pulled-pork", name = "Slow cooker pulled pork",
            prepTime = "15 minutes", performTime = "8 hours",
            recipeIngredient = listOf(
                IngredientDto(display = "4 lb pork shoulder"), IngredientDto(display = "2 tbsp brown sugar"),
                IngredientDto(display = "1 tbsp smoked paprika"), IngredientDto(display = "1 cup barbecue sauce"),
            ),
            recipeInstructions = listOf(
                StepDto(text = "Mix the brown sugar and smoked paprika and rub it all over the pork shoulder."),
                StepDto(text = "Cook on low in the slow cooker for 8 hours, until it pulls apart easily."),
                StepDto(text = "Shred the pork with two forks and stir in the barbecue sauce."),
            ),
        ),
        RecipeDetailDto(
            id = "r8", slug = "crispy-smashed-potatoes", name = "Crispy smashed potatoes",
            totalTime = "50 minutes",
            recipeIngredient = listOf(IngredientDto(display = "2 lb baby potatoes"), IngredientDto(display = "3 tbsp olive oil")),
            recipeInstructions = listOf(
                StepDto(text = "Boil the baby potatoes in salted water for 20 minutes, until tender."),
                StepDto(text = "Drain, smash each one flat on a sheet pan and drizzle with the olive oil."),
                StepDto(text = "Roast at 450°F for 25 minutes, until crisp."),
            ),
        ),
        RecipeDetailDto(
            id = "r7", slug = "garlic-green-beans", name = "Garlic green beans",
            prepTime = "5 minutes", performTime = "10 minutes",
            recipeIngredient = listOf(IngredientDto(display = "1 lb green beans"), IngredientDto(display = "3 cloves garlic, sliced")),
            recipeInstructions = listOf(
                StepDto(text = "Trim the green beans."),
                StepDto(text = "Sauté with the garlic for 10 minutes, until blistered."),
            ),
        ),
    )

    const val NOW = 1_700_000_000_000L
    val today: LocalDate = LocalDate.of(2026, 11, 23)

    val listRecipes = mapOf("r-lasagna" to "Classic lasagna", "r-tacos" to "Chicken tacos", "r-bread" to "Banana bread")

    private fun row(id: String, text: String, label: String?, checked: Boolean = false, vararg recipes: String) = ShoppingRow(
        id = id, text = text, checked = checked, position = 0,
        labelId = label?.lowercase(), labelName = label,
        labelColor = mapOf("Produce" to "#6FAE4F", "Dairy" to "#4A90D9", "Bakery" to "#D4A53C", "Meat" to "#D9736A", "Pantry" to "#8C7AD6")[label],
        pending = false, recipeIds = recipes.toList(),
    )

    val shopping = listOf(
        row("1", "2 yellow onions", "Produce", false, "r-lasagna", "r-tacos"),
        row("2", "3 ripe bananas", "Produce", false, "r-bread"),
        row("3", "1 bunch cilantro", "Produce", false, "r-tacos"),
        row("4", "2 limes", "Produce", true, "r-tacos"),
        row("4b", "Paper towels", null, true),
        row("5", "16 oz ricotta", "Dairy", false, "r-lasagna"),
        row("6", "2 cups shredded mozzarella", "Dairy", false, "r-lasagna", "r-tacos"),
        row("7", "Butter", "Dairy", true, "r-bread"),
        row("8", "Corn tortillas", "Bakery", false, "r-tacos"),
        row("9", "1 lb ground beef", "Meat", false, "r-lasagna"),
        row("10", "1.5 lb chicken thighs", "Meat", false, "r-tacos"),
        row("11", "Lasagna noodles", "Pantry", false, "r-lasagna"),
        row("12", "Coffee beans", null),
    )

    /** Weekly groceries plus a small Household list, as the Shopping Day view merges them. */
    val shoppingDay = shopping.filter { it.id != "4b" }.map { it.copy(listId = "1", listName = "Weekly groceries") } + listOf(
        row("h1", "Toilet paper", null).copy(listId = "3", listName = "Household"),
        row("h2", "Dishwasher pods", null).copy(listId = "3", listName = "Household"),
        row("h3", "Paper towels", null, true).copy(listId = "3", listName = "Household"),
    )

    private fun recipe(id: String, name: String, time: String?, cats: String, tags: String, lastMade: String? = null, rating: Double? = null) =
        RecipeEntity(id, name.lowercase().replace(' ', '-'), name, null, time, null, null, cats, tags, rating, lastMade)

    val recipes = listOf(
        recipe("r1", "Banana bread", "1 hour 10 minutes", "Baking", "Vegetarian", "2026-09-02T10:00:00Z", 5.0),
        recipe("r2", "Chicken tacos with lime crema", "35 minutes", "Mains", "Chicken\nQuick", "2026-11-18T19:00:00Z", 4.5),
        recipe("r3", "Classic lasagna", "1 hour 30 minutes", "Mains", "Beef\nMake ahead", "2026-10-04T19:00:00Z", 5.0),
        recipe("r4", "Miso glazed salmon", "25 minutes", "Mains", "Seafood\nQuick", null, 4.0),
        recipe("r5", "Shakshuka", "40 minutes", "Breakfast", "Vegetarian", "2026-11-21T09:00:00Z"),
        recipe("r6", "Roasted tomato soup", "50 minutes", "Soups & Salads", "Vegetarian", "2026-02-11T18:00:00Z"),
        recipe("r7", "Garlic green beans", "15 minutes", "Sides", "Vegetarian\nQuick", "2026-11-09T18:00:00Z", 4.0),
        recipe("r8", "Crispy smashed potatoes", "50 minutes", "Sides", "Vegetarian", null, 5.0),
        recipe("r9", "Herb rice pilaf", "30 minutes", "Sides", "Vegan"),
    )

    val lasagna = RecipeDetailDto(
        id = "r3", slug = "lasagna", name = "Classic lasagna",
        description = "Layers of rich meat sauce, creamy ricotta and bubbling mozzarella. Worth every minute.",
        recipeYield = "8 servings",
        nutrition = mapOf(
            "calories" to JsonPrimitive("520"), "proteinContent" to JsonPrimitive("31"),
            "carbohydrateContent" to JsonPrimitive("38"), "fatContent" to JsonPrimitive("26"),
            "fiberContent" to JsonPrimitive("4"), "sodiumContent" to JsonPrimitive("910"),
        ), prepTime = "30 min", performTime = "1 hr", totalTime = "1 hr 30 min",
        recipeIngredient = listOf(
            IngredientDto(display = "1 1/2 lb ground beef"),
            IngredientDto(display = "1 yellow onion, diced"),
            IngredientDto(display = "24 oz marinara sauce"),
            IngredientDto(display = "16 oz ricotta"),
            IngredientDto(display = "2 cups shredded mozzarella"),
            IngredientDto(display = "12 lasagna noodles"),
        ),
        recipeInstructions = listOf(
            StepDto(text = "Brown the beef and onion in a large pan, about 8 minutes. Stir in the marinara and simmer for 15 minutes."),
            StepDto(text = "Meanwhile, boil the noodles for 10-12 minutes until al dente, then drain."),
            StepDto(text = "Layer sauce, noodles, ricotta and mozzarella in a 9x13 dish, finishing with sauce and cheese."),
            StepDto(text = "Bake covered at 375°F for 25 minutes, then uncovered for 20 minutes more. Rest for 15 minutes before slicing."),
        ),
    )

    val mealPlan = listOf(
        MealPlanEntity(1, "2026-11-23", "breakfast", null, null, "r1", "banana-bread", "Banana bread"),
        MealPlanEntity(2, "2026-11-23", "dinner", null, null, "r3", "lasagna", "Classic lasagna"),
        MealPlanEntity(6, "2026-11-23", "side", null, null, "r7", "garlic-green-beans", "Garlic green beans"),
        MealPlanEntity(7, "2026-11-24", "dinner", null, null, "r12", "jasmine-rice", "Jasmine rice"),
        MealPlanEntity(3, "2026-11-24", "dinner", null, null, "r11", "lemon-garlic-chicken", "Lemon-garlic chicken"),
        MealPlanEntity(8, "2026-11-24", "dinner", null, null, "r13", "roasted-broccoli", "Roasted broccoli, bell peppers & red onion"),
        MealPlanEntity(9, "2026-11-24", "dinner", null, null, "r14", "yogurt-dill-sauce", "Yogurt-dill sauce"),
        MealPlanEntity(4, "2026-11-25", "lunch", "Leftover lasagna", "Pack for work", null, null, null),
        MealPlanEntity(5, "2026-11-25", "dinner", null, null, "r4", "miso-salmon", "Miso glazed salmon"),
    )

    val eaten = listOf(EatenEntity("e1", "r1", "2026-11-23", "breakfast", 1.5))

    val earlierMeals = listOf(
        MealPlanEntity(20, "2026-11-22", "dinner", null, null, "r4", "miso-salmon", "Miso glazed salmon"),
        MealPlanEntity(21, "2026-11-22", "dinner", null, null, "r12", "jasmine-rice", "Jasmine rice"),
    )

    val timers = listOf(
        CookTimer(1, "Step 4 · Bake covered at 375°F", 25 * 60_000L, endAt = NOW + 14 * 60_000L + 32_000L, recipeName = "Classic lasagna"),
        CookTimer(3, "Step 1 · Stir in the marinara and simmer", 15 * 60_000L, endAt = NOW + 6 * 60_000L + 5_000L, recipeName = "Classic lasagna"),
        CookTimer(2, "Step 2 · Boil the noodles", 10 * 60_000L, done = true, recipeName = "Classic lasagna"),
    )
}
