package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.CachedReminderRecord
import com.example.data.RecurrenceRule
import com.example.data.ThemePreferencesStore
import com.example.data.WidgetStateStore
import com.example.data.WidgetSummarySnapshot
import com.example.ui.theme.LifeLoopThemeId
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("LifeLoop", appName)
    }

    @Test
    fun `widget state store saves loads and clears on sign out`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = WidgetStateStore(context)
        val summary = WidgetSummarySnapshot(
            openPromisesCount = 4,
            overdueCount = 1,
            waitingCount = 2,
            unreadInboxCount = 3,
            nextFocusHeadline = "Follow up on laptop repair"
        )
        store.saveSummary(summary)
        assertEquals(summary, store.loadSummary())

        val reminders = listOf(
            CachedReminderRecord(
                id = "rem_1",
                kind = "promise",
                title = "Return book",
                subtitle = "Made by me · Aarav",
                triggerAtMillis = 1_800_000_000_000L,
                recurrenceWire = RecurrenceRule.WEEKLY.wire,
                deepLinkRoute = "promises"
            )
        )
        store.saveScheduledReminders(reminders)
        assertEquals(reminders, store.loadScheduledReminders())

        store.saveDigestPreferences(enabled = false, briefingTime = "07:30", customReminderTime = "18:00")
        assertFalse(store.isDigestEnabled())
        assertEquals("07:30", store.getBriefingTime())

        store.clearOnSignOut()
        assertEquals(0, store.loadSummary().openPromisesCount)
        assertTrue(store.loadScheduledReminders().isEmpty())
    }

    @Test
    fun `theme preferences store persists theme id mode and reduced motion`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ThemePreferencesStore(context)

        store.saveTheme(
            themeId = LifeLoopThemeId.FOREST,
            themeMode = ThemeMode.DARK,
            reducedMotion = true
        )
        val syncLoaded = store.getCachedThemeSync()
        assertEquals(LifeLoopThemeId.FOREST, syncLoaded.themeId)
        assertEquals(ThemeMode.DARK, syncLoaded.themeMode)
        assertTrue(syncLoaded.reducedMotion)

        val loaded = store.preferencesFlow.first()
        assertEquals(LifeLoopThemeId.FOREST, loaded.themeId)
        assertEquals(ThemeMode.DARK, loaded.themeMode)
        assertTrue(loaded.reducedMotion)
    }
}
