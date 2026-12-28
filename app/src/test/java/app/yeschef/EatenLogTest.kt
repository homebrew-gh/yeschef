package app.yeschef

import app.yeschef.data.Eaten
import app.yeschef.data.EatenLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class EatenLogTest {
    private val day = LocalDate.of(2026, 12, 27)

    /** The AI connector reads this exact wording. */
    @Test fun messageReadsNaturallyAndParsesBack() {
        assertEquals("1.5 servings for dinner on 2026-12-27", EatenLog.message(Eaten(1.5, "dinner", day)))
        assertEquals("1 serving for lunch on 2026-12-27", EatenLog.message(Eaten(1.0, "lunch", day)))
        assertEquals("10 servings for snack on 2026-12-27", EatenLog.message(Eaten(10.0, "snack", day)))
        for (amount in listOf(0.5, 1.0, 2.0, 2.5, 10.0)) {
            val eaten = Eaten(amount, "dinner", day)
            assertEquals(eaten, EatenLog.parse(EatenLog.message(eaten)))
        }
    }

    @Test fun otherTimelineMessagesAreNotEaten() {
        assertNull(EatenLog.parse(null))
        assertNull(EatenLog.parse("Loved it, 2 servings each"))
        assertNull(EatenLog.parse("0 servings for dinner on 2026-12-27"))
        assertNull(EatenLog.parse("1 serving for dinner on 2026-13-40"))
    }
}
