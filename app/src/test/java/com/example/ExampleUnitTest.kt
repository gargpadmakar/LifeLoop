package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.ai.LifeLoopAiService
import com.example.data.InboxCategory
import com.example.data.InboxItem
import com.example.data.InboxStatus
import com.example.data.LifeLoopRepository
import com.example.data.LifeMemory
import com.example.data.PromiseDirection
import com.example.data.PromiseItem
import com.example.data.PromiseStatus
import com.example.data.TimelineEvent
import com.example.data.WaitingCategory
import com.example.data.WaitingItem
import com.example.data.WaitingStatus
import com.example.notifications.ReminderScheduler
import com.example.ui.theme.LifeLoopThemeId
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.resolveLifeLoopColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import kotlin.math.max
import kotlin.math.min

class ExampleUnitTest {

    private fun contrastRatio(foreground: Color, background: Color): Float {
        val l1 = foreground.luminance() + 0.05f
        val l2 = background.luminance() + 0.05f
        return max(l1, l2) / min(l1, l2)
    }

    @Test
    fun allSixThemes_haveAccessibleContrastInBothModes() {
        LifeLoopThemeId.entries.forEach { themeId ->
            listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
                val palette = resolveLifeLoopColors(
                    themeId = themeId,
                    themeMode = mode,
                    systemDark = mode == ThemeMode.DARK
                )
                val expectedDark = mode == ThemeMode.DARK
                assertEquals("${themeId.id} $mode dark flag", expectedDark, palette.isDark)

                val textOnBg = contrastRatio(palette.primaryText, palette.primaryBackground)
                val textOnSurface = contrastRatio(palette.primaryText, palette.surface)
                val secondaryOnSurface = contrastRatio(palette.secondaryText, palette.surface)
                val brandCtaContrast = contrastRatio(palette.onPrimaryBrand, palette.primaryBrand)

                assertTrue("${themeId.id} $mode primaryText/bg contrast=$textOnBg", textOnBg >= 7.0f)
                assertTrue("${themeId.id} $mode primaryText/surface contrast=$textOnSurface", textOnSurface >= 7.0f)
                assertTrue("${themeId.id} $mode secondaryText/surface contrast=$secondaryOnSurface", secondaryOnSurface >= 4.5f)
                assertTrue("${themeId.id} $mode brand CTA contrast=$brandCtaContrast", brandCtaContrast >= 4.5f)
            }
        }
    }

    @Test
    fun systemMode_followsSystemDarkFlag() {
        val darkResolved = resolveLifeLoopColors(LifeLoopThemeId.WARM_SAND, ThemeMode.SYSTEM, systemDark = true)
        val lightResolved = resolveLifeLoopColors(LifeLoopThemeId.MIDNIGHT, ThemeMode.SYSTEM, systemDark = false)
        assertTrue(darkResolved.isDark)
        assertFalse(lightResolved.isDark)
    }

    @Test
    fun promiseOverdueAndTerminalDetection_respectsCompletedAndCancelledStates() {
        val pastDue = System.currentTimeMillis() - 60_000L
        val activePast = PromiseItem(dueDateMillis = pastDue, status = PromiseStatus.ACTIVE.wire)
        val completedPast = PromiseItem(dueDateMillis = pastDue, status = PromiseStatus.COMPLETED.wire)
        val cancelledPast = PromiseItem(dueDateMillis = pastDue, status = PromiseStatus.CANCELLED.wire)

        assertTrue(activePast.isEffectivelyOverdue())
        assertFalse(activePast.isTerminal())
        assertFalse(completedPast.isEffectivelyOverdue())
        assertTrue(completedPast.isTerminal())
        assertFalse(cancelledPast.isEffectivelyOverdue())
        assertTrue(cancelledPast.isTerminal())
        assertEquals(InboxCategory.TASK, InboxCategory.fromWire("unknown"))
    }

    @Test
    fun waitingCategoryAndOverdueDetection_behavesCorrectly() {
        val past = System.currentTimeMillis() - 120_000L
        val pending = WaitingItem(
            title = "HDFC refund",
            ownerName = "HDFC Bank",
            expectedDateMillis = past,
            status = WaitingStatus.PENDING.wire,
            category = WaitingCategory.REFUND.wire
        )
        val received = pending.copy(status = WaitingStatus.RECEIVED.wire)

        assertEquals(WaitingCategory.REFUND, pending.categoryEnum)
        assertEquals(WaitingCategory.OTHER, WaitingCategory.fromWire("nonexistent"))
        assertTrue(pending.isEffectivelyOverdue())
        assertFalse(received.isEffectivelyOverdue())
    }

    @Test
    fun duplicateInboxDetection_normalizesTextAndIgnoresArchived() {
        val normalized = LifeLoopRepository.normalizeContentHash("  Call  Rohan! INR 2,500 ")
        assertEquals("call_rohan_inr_2_500", normalized)

        val archived = InboxItem(
            id = "1",
            title = "Send tax receipt to Priya",
            status = InboxStatus.ARCHIVED.wire
        )
        val unread = InboxItem(
            id = "2",
            title = "Send tax receipt to Priya",
            status = InboxStatus.UNREAD.wire
        )

        assertNull(LifeLoopRepository.findPotentialDuplicateInbox("send tax receipt to priya!", listOf(archived)))
        val match = LifeLoopRepository.findPotentialDuplicateInbox("send tax receipt to priya!", listOf(archived, unread))
        assertNotNull(match)
        assertEquals("2", match?.id)
    }

    @Test
    fun offlineFollowUpDrafts_includeEnglishHindiAndHinglish() {
        val drafts = LifeLoopAiService.buildOfflineFollowUpDrafts(
            subjectTitle = "Security deposit refund",
            personName = "Vikram",
            amountText = "INR 15,000",
            isOverdue = true
        )
        assertFalse(drafts.generatedByAi)
        assertTrue(drafts.english.contains("Vikram"))
        assertTrue(drafts.english.contains("Security deposit refund"))
        assertTrue(drafts.english.contains("INR 15,000"))
        assertTrue(drafts.hindi.contains("नमस्ते"))
        assertTrue(drafts.hinglish.contains("follow-up"))
    }

    @Test
    fun offlineLifeMemorySearch_citesMatchesAndRefusesUnmatchedQueries() {
        val memories = listOf(
            LifeMemory(
                id = "m1",
                title = "Honda City car service",
                content = "Changed engine oil and brake pads at Apex Motors",
                recordedDateMillis = 1_700_000_000_000L
            )
        )
        val promises = listOf(
            PromiseItem(
                id = "p1",
                title = "Return tripod",
                personName = "Ananya",
                direction = PromiseDirection.MADE_TO_ME.wire,
                amountText = "INR 3,000",
                dueDateMillis = 1_700_100_000_000L
            )
        )

        val matched = LifeLoopAiService.searchRecordsOfflineFallback(
            question = "When did I do car service?",
            memories = memories,
            promises = promises,
            waitingItems = emptyList(),
            inboxItems = emptyList(),
            timelineEvents = emptyList()
        )
        assertTrue(matched.foundMatch)
        assertTrue(matched.citations.any { it.id == "mem:m1" })

        val unmatched = LifeLoopAiService.searchRecordsOfflineFallback(
            question = "What is my flight PNR to Tokyo?",
            memories = memories,
            promises = promises,
            waitingItems = emptyList(),
            inboxItems = emptyList(),
            timelineEvents = emptyList()
        )
        assertFalse(unmatched.foundMatch)
        assertTrue(unmatched.citations.isEmpty())
    }

    @Test
    fun reminderScheduler_computeNextDelay_schedulesTodayOrNextDay() {
        val baseCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.MARCH)
            set(Calendar.DAY_OF_MONTH, 15)
            set(Calendar.HOUR_OF_DAY, 7)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val sevenAm = baseCal.timeInMillis

        // 08:00 is 1 hour after 07:00
        val sameDayDelay = ReminderScheduler.computeNextDelayForTime("08:00", sevenAm)
        assertEquals(3_600_000L, sameDayDelay)

        // 06:30 already passed at 07:00, so it must schedule 23.5 hours later (next day)
        val nextDayDelay = ReminderScheduler.computeNextDelayForTime("06:30", sevenAm)
        assertEquals(23 * 3_600_000L + 1_800_000L, nextDayDelay)
    }
}
