package app.yeschef.data

import java.math.BigDecimal
import java.time.LocalDate

/** One dish that was eaten: how many servings, at which meal, on which day. */
data class Eaten(val servings: Double, val meal: String, val date: LocalDate)

/**
 * How an eaten dish is written on its recipe's timeline in Mealie. Mealie has no food log,
 * so the servings, meal and day go in the entry's message, which reads fine in Mealie too:
 * "1.5 servings for dinner on 2026-12-27". The AI connector (mealie-startos, mcp/src/eaten.ts)
 * reads the same wording, so change both together.
 */
object EatenLog {
    const val SUBJECT = "Ate this"

    private val MESSAGE = Regex("""^\s*(\d+(?:\.\d+)?) servings? for ([a-z]+) on (\d{4}-\d{2}-\d{2})\b""", RegexOption.IGNORE_CASE)

    fun message(eaten: Eaten): String {
        val amount = BigDecimal.valueOf(eaten.servings).stripTrailingZeros().toPlainString()
        return "$amount ${if (eaten.servings == 1.0) "serving" else "servings"} for ${eaten.meal.lowercase()} on ${eaten.date}"
    }

    fun parse(message: String?): Eaten? {
        val (servings, meal, date) = MESSAGE.find(message.orEmpty())?.destructured ?: return null
        return Eaten(
            servings = servings.toDouble().takeIf { it > 0 } ?: return null,
            meal = meal.lowercase(),
            date = runCatching { LocalDate.parse(date) }.getOrNull() ?: return null,
        )
    }
}
