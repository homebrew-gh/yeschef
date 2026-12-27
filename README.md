<p align="center">
  <img src="zapstore/icon.png" alt="YesChef icon" width="96">
</p>

# YesChef

YesChef is a native Android app for [Mealie](https://mealie.io), the self-hosted recipe manager. It
gives you your recipes, meal plan and shopping lists on an Android phone or tablet, and keeps working
in the store or kitchen when you have no signal. Mealie stays the source of truth; YesChef caches
everything locally and syncs edits back when it can reach your server.

It's free, open source (MIT) and has no accounts, ads, tracking or subscription. It talks only to
your own Mealie server.

<p align="center">
  <img src="app/src/test/snapshots/images/app.yeschef.screens_ScreenshotTest_shopping.png" alt="Shopping list sorted by aisle" width="24%">
  <img src="app/src/test/snapshots/images/app.yeschef.screens_ScreenshotTest_recipes.png" alt="Cookbook" width="24%">
  <img src="app/src/test/snapshots/images/app.yeschef.screens_ScreenshotTest_recipeCookMode.png" alt="Cook mode" width="24%">
  <img src="app/src/test/snapshots/images/app.yeschef.screens_ScreenshotTest_shoppingDark.png" alt="Dark theme" width="24%">
</p>

## Features

- **Shopping lists sorted by aisle.** Items are grouped into store sections from Mealie's labels,
  in the order you set in Mealie. Each item gets a colour stripe and tag for the recipe it came
  from, and you can filter the list to one recipe. Tick items or add new ones offline. Items you
  type in by hand start under Other; tap the **magic wand** at the top and Mealie's ingredient
  parser (its AI parser, if Mealie has AI set up) links them to foods Mealie already knows, so they
  move into those foods' aisles. Items that aren't a known food stay under Other; long-press any
  item to move it into a store section and optionally remember that aisle for future lists.
- **I have some.** Long-press an item with an amount (the list wants 3 bell peppers and you have
  2) and set how many you still need; the item changes to 1 bell pepper on the list, offline too,
  and Mealie gets the new amount on the next sync. **Move to aisle** is on the same sheet.
- **Multiple lists.** Switch, create, rename and delete lists. **Clear cart** removes everything
  you've ticked, and **Uncheck all** starts the list over. The screen reopens the list you
  were last on, even after a restart.
- **Shopping Day.** Shop from several lists at once, say Weekly meals plus a small Household list
  for toilet paper and dish soap. Tap **Shopping Day** on the shopping screen and pick the lists
  (YesChef remembers them). You get one list sorted by store section, each item tagged with the
  list it's on. Ticking an item updates its own list, and the add bar lets you pick which list a
  new item goes on.
- **Cookbook.** Recipes read like a cookbook, with horizontal chapter shelves in the "All" view (tap any chapter for a full grid), chapters from Mealie categories, and filter chips
  from protein and style tags (see [the cookbook scheme](#the-cookbook-categories-and-tags)). Sort by name, newest, rating,
  quickest or "not made in a while", or let the dice pick something.
- **Cook mode ("Let's cook!").** Large text, screen stays awake, tap step numbers to check them off, and each step shows the ingredients it needs
  ("You'll need") while the full ingredient list tucks neatly at the top on phones. Switching to Shopping, Meal plan, or another recipe keeps your cook session alive (with checked ingredients, completed steps, scaling, and step position intact) and pins a one-tap **Return** bar above the timers. When you finish, YesChef offers to mark the recipe as cooked. Starting it, for one
  recipe or a whole meal, plays a one-second scene picked at random: a wok tossing stir-fry, a
  cleaver chopping a carrot, or a pot steaming. Tap to skip; it's off when animations are turned off
  on the phone. In whole-meal cook mode, you can check off steps as you finish them, nudge the
  timeline `−5 min` or `+5 min` if you run ahead or behind, filter by dish, scale any dish's
  servings, see hands-off oven/simmer steps at a glance, and jump straight back to the active step.
- **Cooking notes.** Tap the mic in cook mode and say what happened ("needed 10 more minutes").
  Notes are tagged with the step on screen and saved to the recipe's timeline in Mealie, ready for
  an assistant to review.
- **Kitchen tools.** The scale button in cook mode and whole-meal cook mode opens a
  sheet over the page with a unit converter (cups, spoons, fl oz, pints, quarts, gallons, ml, l,
  g, kg, oz and lb) and a kitchen reference: safe meat temperatures, steak doneness, oven
  temperatures with gas marks, substitutions, measures, pan sizes, eggs and grains, and food
  safety. The book button in the cookbook opens the reference too.
- **Timers.** Times in the steps ("bake 25 minutes", "10-12 min") become chips you tap to start a
  timer, labelled with the step and recipe. Run several at once from the tray or the notification.
  A finished timer rings with your alarm sound, even when the app is closed.
- **Servings scaler.** Scales every amount, including ones Mealie hasn't parsed.
- **Nutrition.** Mealie's per-serving calories and macros summarized on the collapsed card and expanded in full when tapped.
- **Recipe photos.** Take one with the camera or pick one from the gallery.
- **Add recipes from a link or a photo.** Tap the **+** button in the cookbook's bottom corner and paste a recipe page's link,
  or share a page to YesChef from your browser. Mealie imports it and the recipe opens. If Mealie
  has an AI provider set up (group settings, AI), the AI reads pages Mealie's own reader can't, and
  **From a photo** appears: snap a cookbook page or recipe card (or pick up to 4 photos) and the AI
  writes it up. The photo option needs an image provider in Mealie's AI settings. Imports need the
  server, so they don't work offline.
  After an import, YesChef splits combined lines ("salt and pepper, to taste"), runs Mealie's ingredient parser over the new recipe (the AI parser when
  Mealie has AI), validates fuzzy matches against Mealie's food names, plurals and aliases (so "peanut butter" doesn't link to "butter"), and links each line to a food so the ingredients land in their aisles on a
  shopping list. Foods Mealie didn't have yet are created without an aisle; give them a label in
  Mealie, or let an assistant do it. It also picks a chapter from the page's own course (Main
  Course, Side Dish, Cocktails...) or a name that says it (soup, salad), and tags from the foods
  (Chicken, Beef, Seafood...) and from the page's keywords. Only categories and tags you already
  have in Mealie are used; none are made up. Vegetarian and Vegan are only tagged when the page
  says so.
- **Edit recipes by hand.** Change the name, description, servings, prep/cook/total times,
  ingredients (add, remove, reorder, one per line, amount first) and steps. Works offline; Mealie
  re-reads new and changed ingredient lines when the edit syncs, so they still scale and go on the
  shopping list properly. Leave a time blank if you don't know it; cook time 0 means no cooking.
- **Add any recipe to any grocery list.** Pick the list (or make a new one), choose the servings and
  untick what you already have. Works offline; Mealie scales and merges the lines on the next sync.
- **Share, print, edit or delete any recipe.** The **⋮** menu in a recipe's top bar lets you edit the recipe, send it as text (messages, email,
  notes) or as a PDF, open Android's print dialog (which can also save a PDF), or permanently delete the recipe after confirming. Amounts match the
  servings you've picked.
- **Meal plan.** The next three weeks; planned recipes are downloaded ahead so they open offline. "Past week" at the top opens the last seven days, so a meal that didn't get made can be opened or moved to today ("Make it today"). Cooking out of order? **Make it today** on an upcoming meal trades it with today's meal in one tap, with **Undo**; **⋮ > Swap with another meal** trades any two upcoming meals, and **Swap** beside a day trades whole days.
- **I ate this.** On today's meals and the past week's, tap **I ate this** and set how many servings you had of each dish. The card then shows what you logged; tap it to change it or take it back. Works offline. Each dish becomes an "Ate this" entry on its recipe's timeline in Mealie, and with the [mealie-startos](https://github.com/homebrew-gh/mealie-startos) AI connector your assistant can read them with the calories and macros for the servings you ate (from each recipe's nutrition facts). Only planned recipes can be logged, and you see only your own entries.
- **Phone and tablet.** On a tablet, a recipe opens as a two-pane cookbook spread — ingredients on the left, method steps on the right — in both reading and cook mode.
- **Light, dark or system theme.**

## Screenshots

| Shopping | Cart | Cookbook | Sides chapter |
| --- | --- | --- | --- |
| ![Shopping list](app/src/test/snapshots/images/app.yeschef.screens_ScreenshotTest_shopping.png) | ![Cart with ticked items](app/src/test/snapshots/images/app.yeschef.screens_ScreenshotTest_shoppingCart.png) | ![Cookbook](app/src/test/snapshots/images/app.yeschef.screens_ScreenshotTest_recipes.png) | ![Sides chapter](app/src/test/snapshots/images/app.yeschef.screens_ScreenshotTest_recipesSides.png) |
| **Recipe** | **Cook mode** | **Meal plan** | **Dark theme** |
| ![Recipe](app/src/test/snapshots/images/app.yeschef.screens_ScreenshotTest_recipeDetail.png) | ![Cook mode](app/src/test/snapshots/images/app.yeschef.screens_ScreenshotTest_recipeCookMode.png) | ![Meal plan](app/src/test/snapshots/images/app.yeschef.screens_ScreenshotTest_mealPlan.png) | ![Dark theme](app/src/test/snapshots/images/app.yeschef.screens_ScreenshotTest_shoppingDark.png) |

On a tablet:

![Tablet cookbook](app/src/test/snapshots/images/app.yeschef.screens_ScreenshotTest_tabletRecipes.png)

These are rendered from the app's code by the screenshot tests, so they always match the current
version. Sample recipes are made up.

## What you need

- **A Mealie server** (Mealie v3; developed against v3.31). Any Mealie install works. If you run a
  [Start9](https://start9.com) server, [mealie-startos](https://github.com/homebrew-gh/mealie-startos)
  packages Mealie for StartOS 0.4 and adds an optional AI connector for Claude and other assistants.
- **An Android phone or tablet** running Android 10 or newer.
- **A way to reach the server from your phone**: your home network, or a VPN such as WireGuard when
  you're out (see [Reaching your server](#reaching-your-server)).

## Install

YesChef isn't on Google Play. Install the APK directly:

1. On your phone or tablet, open the [latest release](https://github.com/homebrew-gh/yeschef/releases/latest)
   and download `yeschef-<version>.apk`.
2. Open it. Android asks you to allow installs from your browser or file manager the first time.
3. To update, install a newer APK the same way. It replaces the app in place and keeps your data,
   because every release is signed with the same key.

You can also let [Obtainium](https://obtainium.imranr.dev) keep it up to date: add
`https://github.com/homebrew-gh/yeschef` as an app.

YesChef is also listed on [Zapstore](https://zapstore.dev), which installs and updates it for you.

## First run

1. In Mealie, open your profile, go to **API Tokens**, create a token and copy it.
2. In YesChef, enter your server address, for example `https://mealie.example.com` or
   `http://192.168.1.20:9000`. YesChef adds `/api` itself.
3. Paste the token and tap **Connect**. You can also sign in with your Mealie username and password
   instead; YesChef uses them once to create a long-lived API token named "YesChef" (you'll see it
   under **API Tokens**) and doesn't store the password.

You can change the server, token and theme later in **Settings**.

## Reaching your server

YesChef needs to reach Mealie whenever it syncs, but works offline in between. At home your Wi-Fi is
enough. Away from home, the simplest safe option is a VPN to your home network, so Mealie never has
to be exposed to the internet:

- **WireGuard** (or Tailscale, or your router's VPN): turn it on and use the address you'd use at
  home. YesChef syncs automatically as soon as a VPN connects.
- **Start9**: StartOS has WireGuard built in. Connect it, then use one of the addresses StartOS lists
  for Mealie's **Web UI and API** interface.

### HTTPS with your own certificate (Start9 and self-signed)

Android apps don't trust certificate authorities you install yourself unless they opt in. YesChef
opts in, so you only need to install your CA on the device once:

1. Get the CA certificate. On Start9, download your server's **Root CA** from StartOS (see Start9's
   guide to trusting your Root CA). For your own setup, use the CA that signed Mealie's certificate.
2. On Android: **Settings > Security & privacy > More security settings > Encryption & credentials >
   Install a certificate > CA certificate**, then pick the file. (Menu names vary a little by phone.)

A certificate that is self-signed but not a CA can't be installed this way; put it behind a CA, or
use plain `http://` inside the VPN. YesChef allows plain HTTP because the VPN already encrypts the
traffic, but your token travels unencrypted if you use HTTP without a VPN.

## The cookbook: categories and tags

The Recipes tab reads like a cookbook. Its chapters come from Mealie **categories**, and its filter chips come from **tags**. Give each recipe one category and as many tags as fit. This scheme is what the app expects:

| Mealie field | Use it for | Values |
| --- | --- | --- |
| Category (one per recipe) | Chapter | Mains, Sides, Soups & Salads, Breakfast, Desserts, Baking, Starters & Snacks, Drinks, Sauces & Basics |
| Tags: protein | Filter chips | Chicken, Beef, Pork, Lamb, Turkey, Seafood, Vegetarian, Vegan |
| Tags: style | Search and future filters | Quick (under 30 min), Slow cooker, Grill, One pot, Make ahead, Weeknight, Freezer friendly |

Common alternatives are understood too. "Main course", "Dinner" and "Entree" go under Mains, and "Side dish" goes under Sides. "Fish" and "Shrimp" count as Seafood. Any other category becomes a chapter of its own, after the standard ones. Recipes with no category go under "More recipes".

**Last cooked** is Mealie's "last made" date. When you leave cook mode the app asks "Mark as cooked?", and the date then shows on the recipe card. Sort by "Not made in a while" to find old favourites. The dice button picks a random recipe and skips anything cooked in the last two weeks. It rolls from Mains unless you pick another chapter (Drinks, Sides, Desserts, or Anything) with the small arrow beside it; your pick is remembered. It also honours the search box and protein chips. A die tumbles for about a second, then the recipe pops up with "Let's cook" and "Roll again" (no animation if animations are turned off on the phone).

### Letting an AI assistant organise your library

Tagging a big library by hand is tedious, so let an assistant do it. With
[mealie-startos](https://github.com/homebrew-gh/mealie-startos), turn on its AI connector and add it
to Claude (or another assistant that supports MCP connectors). The connector's recipe tools already
describe this scheme, so you can just ask "sort all my recipes into chapters and tag them by
protein", or "I made the chili last night" to set its last-cooked date. With other setups, paste the
table above into your assistant's instructions and give it access to Mealie's API.

## Cooking notes

In cook mode, the mic button takes a quick spoken note with Android's own speech recognizer (on the phone, offline when your phone supports it; no server model needed). Each note records the time and the step on screen, and a brief snackbar previews what was heard with an **Edit** shortcut. If the phone has no speech recognizer, the button opens a box to type in instead.

Notes stay on the phone, even if the app is closed, until you leave cook mode (or finish a whole-meal cook). Then YesChef shows them so you can fix, delete or add to them, and **Save to Mealie** adds them to each recipe's timeline as one "Cook notes" entry (noting the scaled servings or co-cooked dishes when relevant, and marking the recipe as cooked if ticked). Like other edits, this works offline and goes with the next sync. **Keep for later** leaves them on the phone, and the recipe page shows a button to save them.

On a recipe page, permanent recipe **Notes** and dated **Cook log** entries sit collapsed at the bottom so they stay out of the way while cooking, with a quiet **Add a cooking note** button for thoughts after dinner. With the [mealie-startos](https://github.com/homebrew-gh/mealie-startos) AI connector, ask your assistant something like "review my recent cooking notes and suggest fixes": its `list_cook_notes` tool reads them, and it can update the recipe once you agree.

## Scaling and nutrition

The **Serves** control next to Ingredients scales every amount, including the "You'll need" boxes in cook mode. It changes the number at the start of each ingredient line ("1 1/2 lb" becomes "2¼ lb"), so ingredients Mealie hasn't parsed scale too. Lines with no amount, like "salt to taste", are left as they are. Recipes without a serving count get a ×½ to ×4 multiplier instead. **Nutrition** shows Mealie's per-serving values in a small section that expands when tapped.

## Kitchen tools: converter and reference

The scale button at the top of cook mode and whole-meal cook mode opens Kitchen tools in a sheet, so you don't lose your place. It has two tabs, and remembers which one you used last.

**Converter.** Type an amount, pick its unit, and it shows that amount in every other unit. Volumes are US measures (1 cup = 236.6 ml, 16 tbsp). Weight and volume only convert into each other once you pick an ingredient, because a cup of flour (125 g) weighs far less than a cup of sugar (200 g). The built-in list covers common ingredients (water, milk, oil, butter, honey, flours, sugars, cocoa, cornstarch, rice, oats, table salt) at typical weights for a level cup, so treat those as good to a few percent. Everything works offline. The list is in `data/cook/UnitConversion.kt` if you want to add an ingredient.

**Reference.** Static tables for everyday cooking, also reachable from the book button at the top of the cookbook:

- **Meat temps:** USDA safe internal temperatures (with rest times), steak and roast doneness, and the higher temperatures that make thighs, pulled pork and brisket tender.
- **Oven:** °F, °C and gas mark, with a note for fan ovens.
- **Swaps:** common substitutions for baking, dairy and savory cooking (buttermilk, eggs, baking powder, cake flour, kosher salt and more).
- **Measures:** US spoon and cup equivalents with millilitres, plus sticks of butter and lemon juice.
- **Pans:** common pan sizes in inches and centimetres and how much each holds, for swapping one for another.
- **Eggs & grains:** boiled egg times, and water and simmer times for rice, quinoa, oats, couscous and lentils.
- **Food safety:** fridge, freezer and danger-zone temperatures, how long raw and cooked food keeps, and how to thaw.

Safe temperatures, storage and thawing follow USDA guidance (FoodSafety.gov); the rest are standard cookbook figures. Celsius for meat temperatures is worked out from Fahrenheit so the two can't disagree. Tablets show the tables two to a row. Everything is offline; the tables are plain lists in `data/cook/KitchenReference.kt`.

## How sync works

Mealie has no "changed since" query for lists and meal plans, so each sync pushes queued edits
first, then re-pulls recipes (summaries), shopping lists and the meal plan in full. For one
household's data this is small. A sync runs when a VPN connects, when the app comes
to the foreground, about every 30 minutes, and right after each edit (WorkManager retries with
backoff while the server is unreachable). Local edits that haven't been sent are never overwritten
by server data.

## Troubleshooting

- **Setup can't connect.** Open the same address in the phone's browser. If that fails
  too, the phone can't reach the server: check the VPN is on and the address and port are right.
  If the browser warns about the certificate, install your CA (see above).
- **Works in the browser but not in YesChef.** Check the address has no extra path (use
  `https://host`, not `https://host/g/home`), and that the API token hasn't been deleted in Mealie.
- **"Mealie rejected the API token" after a couple of days.** Older versions kept the
  48-hour login session when you signed in with a password, so sync stopped once it expired. Update
  YesChef, then in **Settings > Change server or token** paste a token from Mealie's **API Tokens**.
- **Shopping items aren't grouped by aisle.** Grouping uses Mealie labels on foods. Give foods a
  label in Mealie (or let an assistant do it), and set the label order in the shopping list's
  settings.
- **Recipes have no chapters.** Give them Mealie categories (see the cookbook scheme above).
- **"App not installed" when updating.** The installed copy was signed with a different key (for
  example a debug build from CI). Uninstall it once, then install the release APK.
- **Timer doesn't ring.** Allow notifications for YesChef, and on Android 12+ allow **Alarms &
  reminders** in the app's settings.
- **Edits don't show up in Mealie.** They're queued until the server is reachable. Open the app
  with the VPN on, or pull down on the shopping list to sync now.

## Contributing

YesChef is maintained as-is for one household's use. It's MIT-licensed, so you're welcome to fork
it, and pull requests are welcome too: bug fixes, new features, translations, or a version for
another platform. There's no roadmap and no promise of support, so please don't expect issues to be
worked on unless you're bringing a fix. Keep pull requests small and focused, and include a
screenshot test for UI changes (CI renders the screenshots onto the pull request).

## Development

### Building

Requires JDK 17 and the Android SDK (API 35).

```sh
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest
```

Every push and pull request is built by GitHub Actions; the debug APK is attached to the run as
the `yeschef-debug-apk` artifact, so you can sideload it without a local Android setup.

### Layout

```
app/src/main/java/app/yeschef/
  data/remote/   Mealie REST API (Retrofit + kotlinx.serialization)
  data/local/    Room cache and queued edits
  data/          Repository (sync), shopping sort logic, settings
  data/sync/     WorkManager sync worker and scheduling
  ui/            Compose screens: setup, shopping, recipes, meal plan, settings
```

### Release signing key (maintainers and forks)

Run on any computer with a JDK (`keytool` also ships with Android Studio):

```sh
keytool -genkeypair -v -keystore yeschef.jks -storetype PKCS12 -alias yeschef \
  -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=YesChef"
# choose a strong password when asked

base64 -w0 yeschef.jks > yeschef.jks.b64    # macOS: base64 -i yeschef.jks -o yeschef.jks.b64
```

Then in GitHub: **Settings > Secrets and variables > Actions > New repository secret**, add:

| Secret | Value |
|---|---|
| `YESCHEF_KEYSTORE_BASE64` | contents of `yeschef.jks.b64` |
| `YESCHEF_KEYSTORE_PASSWORD` | the password you chose |
| `YESCHEF_KEY_ALIAS` | `yeschef` |
| `YESCHEF_KEY_PASSWORD` | the same password (PKCS12 uses one password) |

Keep `yeschef.jks` and its password somewhere safe (a password manager), then delete the
`.b64` file. If the key is ever lost, the next build can't update the app and you'd have to
uninstall once. Without the secrets, CI still builds but signs with a throwaway key.

### Publishing to Zapstore

The listing is configured in [`zapstore.yaml`](zapstore.yaml), with the icon in `zapstore/`. See
[`zapstore/PUBLISHING.md`](zapstore/PUBLISHING.md) for the one-time setup and how each release gets
published.

## License

YesChef is released under the [MIT License](LICENSE). DM Serif Display is under the SIL Open Font
License (see `licenses/`). Mealie is a separate project by the Mealie contributors; YesChef isn't
affiliated with it.
