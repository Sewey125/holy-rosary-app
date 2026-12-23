package com.holyrosary.app

import android.content.Intent
import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.Visibility
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isEnabled
import androidx.test.espresso.matcher.ViewMatchers.isNotEnabled
import androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility
import androidx.test.espresso.matcher.ViewMatchers.withContentDescription
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.rule.GrantPermissionRule
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.not
import org.junit.Before
import org.junit.Rule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RosaryAppTest {

    // Grant the microphone up front so the Listen test doesn't stop at a permission dialog.
    @get:Rule
    val mic: GrantPermissionRule = GrantPermissionRule.grant(android.Manifest.permission.RECORD_AUDIO)

    @Before
    fun englishStandardRosary() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        Settings.clear(context)
        PrayerLog.clear(context)
        RosaryProgress.clear(context)
        BibleProgress.clear(context)
        SeasonTheme.overrideColor = null
    }

    @Test
    fun prayerRecordShowsCompletedRosaries() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val yesterday = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, -1) }.time
        PrayerLog.record(context, MysterySet.JOYFUL, 53, yesterday)
        PrayerLog.record(context, MysterySet.SORROWFUL, 53)
        PrayerLog.record(context, MysterySet.GLORIOUS, 203)
        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.prayerRecordCard)).perform(scrollTo()).check(matches(isDisplayed()))
            onView(withId(R.id.recordTotal)).check(matches(withText("3")))
            onView(withId(R.id.recordStreak)).check(matches(withText("2")))
            onView(withId(R.id.recordHailMarys)).check(matches(withText("309")))
            Screenshots.take("00e_prayer_record")
        }
    }

    @Test
    fun dailyReminderPostsANotification() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val manager = context.getSystemService(android.app.NotificationManager::class.java)
        manager.cancelAll()
        RosaryReminder.show(context)
        Thread.sleep(500)
        val posted = manager.activeNotifications.map { it.notification.extras.getString(android.app.Notification.EXTRA_TITLE) }
        assertEquals(listOf("Time to pray the Holy Rosary"), posted)
        manager.cancelAll()
        ActivityScenario.launch(MainActivity::class.java).use {
            openTab(R.id.nav_settings)
            onView(withId(R.id.reminderSwitch)).perform(scrollTo()).check(matches(isDisplayed()))
            Screenshots.take("00j_settings_reminder")
        }
    }

    @Test
    fun calendarShowsBothRites() {
        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.riteSeason)).check(matches(withText(containsString("Syro-Malabar"))))
            onView(withId(R.id.calendarButton)).perform(click())
            onView(withId(R.id.calendarTitle)).check(matches(withText("Liturgical Calendar")))
            Screenshots.take("00f_calendar_syro_malabar")
            onView(withId(R.id.riteLatin)).perform(click())
            onView(withId(R.id.dayDetail)).check(matches(withText(containsString("Vestments"))))
            Screenshots.take("00g_calendar_latin")
            onView(withId(R.id.nextMonth)).perform(click())
            Screenshots.take("00h_calendar_latin_next_month")
        }
    }

    @Test
    fun themeFollowsTheVestments() {
        listOf("GREEN", "PURPLE", "RED", "ROSE", "WHITE").forEach { color ->
            SeasonTheme.overrideColor = color
            ActivityScenario.launch(MainActivity::class.java).use {
                onView(withId(R.id.todayTitle)).check(matches(isDisplayed()))
                Screenshots.take("00t_theme_${color.lowercase()}")
            }
        }
        SeasonTheme.overrideColor = null
    }

    private fun next() = onView(withId(R.id.nextButton)).perform(click())

    private fun nextTimes(n: Int) = repeat(n) { next() }

    private fun openTab(id: Int) = onView(withId(id)).perform(click())

    @Test
    fun todayShowsFeastReadingsPrayersAndRosary() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val feast = LiturgicalCalendar.dayFor(context, java.util.Date())
        val todaysSet = MysterySet.forToday()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            if (feast != null) {
                onView(withId(R.id.todayTitle)).check(matches(withText(feast.latin)))
                onView(withId(R.id.feastName)).check(matches(withText(containsString(feast.displayName))))
            }
            onView(withId(R.id.readingsCard)).perform(scrollTo()).check(matches(isDisplayed()))
            onView(withId(R.id.prayerChips)).perform(scrollTo())
            onView(withText("Angelus")).check(matches(isDisplayed()))
            onView(withContentDescription(todaysSet.displayName)).perform(scrollTo()).check(matches(isDisplayed()))

            // Give the readings up to 20 s to download (the emulator may be offline).
            var loaded = false
            repeat(40) {
                if (!loaded) {
                    scenario.onActivity { a -> loaded = a.findViewById<View>(R.id.readingsStatus).visibility != View.VISIBLE }
                    if (!loaded) Thread.sleep(500)
                }
            }
            onView(withId(R.id.todayScroll)).perform(androidx.test.espresso.action.ViewActions.swipeDown())
            Screenshots.take("00_today")

            // The saint's picture comes from Wikipedia: wait for it, but don't fail when offline.
            var saint = false
            repeat(30) {
                if (!saint) {
                    scenario.onActivity { a -> saint = a.findViewById<View>(R.id.saintSection).visibility == View.VISIBLE }
                    if (!saint) Thread.sleep(500)
                }
            }
            if (saint) {
                Thread.sleep(1500)
                onView(withId(R.id.saintCard)).perform(scrollTo())
                Screenshots.take("00s_saint_of_the_day")
                onView(withId(R.id.todayScroll)).perform(androidx.test.espresso.action.ViewActions.swipeDown())
            }

            onView(withId(R.id.prayerChips)).perform(scrollTo())
            onView(withText("Angelus")).perform(click())
            onView(withId(R.id.prayerTitle)).check(matches(withText("Angelus")))
            Screenshots.take("00c_angelus")
            pressBack()

            onView(withId(R.id.readingsCard)).perform(scrollTo(), click())
            onView(withId(R.id.dateText)).check(matches(isDisplayed()))
            Thread.sleep(if (loaded) 1500 else 8000)
            Screenshots.take("00b_readings")
        }
    }

    @Test
    fun prayersTabListsThePrayerBook() {
        ActivityScenario.launch(MainActivity::class.java).use {
            openTab(R.id.nav_prayers)
            onView(withId(R.id.prayersTitle)).check(matches(withText("Prayers")))
            onView(withText("Litany of the Blessed Virgin Mary")).perform(click())
            onView(withId(R.id.prayerBody)).check(matches(withText(containsString("Queen of the most holy Rosary, pray for us."))))
            Screenshots.take("00i_litany")
            pressBack()
            onView(withText("Divine Mercy Chaplet")).perform(scrollTo(), click())
            onView(withId(R.id.prayerBody)).check(matches(withText(containsString("Jesus, I trust in You."))))
            pressBack()
            onView(withText("Memorare")).perform(scrollTo()).check(matches(isDisplayed()))
            Screenshots.take("00d_prayers_tab")
        }
    }

    @Test
    fun homeShowsTodaysMysteries() {
        val today = MysterySet.forToday()
        ActivityScenario.launch(MainActivity::class.java).use {
            openTab(R.id.nav_rosary)
            onView(withId(R.id.setLabel)).check(matches(withText("TODAY'S MYSTERIES")))
            onView(withId(R.id.setName)).check(matches(withText(today.displayName)))
            today.mysteries.forEach { mystery ->
                onView(withText(mystery.title))
                    .check(matches(withEffectiveVisibility(Visibility.VISIBLE)))
            }
            Screenshots.take("01_home_today")
        }
    }

    @Test
    fun canPickDifferentMysteries() {
        val other = MysterySet.values().first { it != MysterySet.forToday() }
        ActivityScenario.launch(MainActivity::class.java).use {
            openTab(R.id.nav_rosary)
            onView(withId(R.id.changeSetButton)).perform(scrollTo(), click())
            Screenshots.take("02_choose_mysteries_dialog")
            onView(withText(other.displayName)).inRoot(isDialog()).perform(click())
            onView(withId(R.id.setLabel)).check(matches(withText("SELECTED MYSTERIES")))
            onView(withId(R.id.setName)).check(matches(withText(other.displayName)))
            onView(withText(other.mysteries[0].title))
                .check(matches(withEffectiveVisibility(Visibility.VISIBLE)))
            Screenshots.take("03_home_other_set")
        }
    }

    @Test
    fun beginButtonOpensPrayerScreen() {
        ActivityScenario.launch(MainActivity::class.java).use {
            openTab(R.id.nav_rosary)
            onView(withId(R.id.startButton)).perform(scrollTo(), click())
            onView(withId(R.id.stageText)).check(matches(withText("OPENING PRAYERS")))
            onView(withId(R.id.prayerName)).check(matches(withText("Sign of the Cross")))
            onView(withId(R.id.previousButton)).check(matches(isNotEnabled()))
        }
    }

    @Test
    fun prayFullRosaryWithCountingAndAlerts() {
        val set = MysterySet.JOYFUL
        val intent = Intent(ApplicationProvider.getApplicationContext(), PrayerActivity::class.java)
            .putExtra(PrayerActivity.EXTRA_SET, set.name)

        ActivityScenario.launch<PrayerActivity>(intent).use { scenario ->
            // Opening prayers, with the rosary drawn
            onView(withId(R.id.stageText)).check(matches(withText("OPENING PRAYERS")))
            onView(withId(R.id.rosaryView)).check(matches(isDisplayed()))
            onView(withId(R.id.mysteryImage)).check(matches(isDisplayed()))
            Screenshots.take("04_prayer_sign_of_cross")
            nextTimes(3) // Sign of the Cross, Creed, Our Father
            onView(withId(R.id.counterText)).check(matches(withText("Hail Mary 1 of 3")))
            Screenshots.take("05_opening_hail_mary")

            // Back button goes back one prayer
            onView(withId(R.id.previousButton)).check(matches(isEnabled())).perform(click())
            onView(withId(R.id.prayerName)).check(matches(withText("Our Father")))
            next()

            nextTimes(4) // 3 Hail Marys + Glory Be

            for (d in 0..4) {
                val mystery = set.mysteries[d]
                val ordinal = MysterySet.ordinal(d)

                // Mystery announcement
                onView(withId(R.id.stageText)).check(matches(withText("DECADE ${d + 1} OF 5")))
                onView(withId(R.id.mysteryTitle)).check(matches(withText(mystery.title)))
                onView(withId(R.id.prayerName)).check(matches(withText("$ordinal Joyful Mystery")))
                if (d == 0) Screenshots.take("06_first_mystery_announced")
                next()

                onView(withId(R.id.prayerName)).check(matches(withText("Our Father")))
                next()

                // Ten Hail Marys, counted
                for (i in 1..10) {
                    onView(withId(R.id.prayerName)).check(matches(withText("Hail Mary")))
                    onView(withId(R.id.counterText)).check(matches(withText("Hail Mary $i of 10")))
                    if (d == 0 && i == 6) Screenshots.take("07_hail_mary_6_of_10")
                    // Before the first 10 the banner must not show (later, the previous one may still be fading).
                    if (d == 0 && i < 10) onView(withId(R.id.alertBanner)).check(matches(not(isDisplayed())))
                    next()
                }

                // Alert right after the 10th Hail Mary
                onView(withId(R.id.alertBanner))
                    .check(matches(isDisplayed()))
                    .check(matches(withText(containsString("10 Hail Marys"))))
                    .check(matches(withText(containsString("$ordinal Joyful Mystery complete"))))
                if (d == 0) Screenshots.take("08_ten_hail_marys_alert")
                if (d == 4) Screenshots.take("09_fifth_mystery_alert")

                onView(withId(R.id.prayerName)).check(matches(withText("Glory Be")))
                onView(withId(R.id.counterText)).check(matches(withText("10 of 10 Hail Marys")))
                next()
                onView(withId(R.id.prayerName)).check(matches(withText("O My Jesus")))
                next()
            }

            // Closing prayers
            onView(withId(R.id.stageText)).check(matches(withText("CLOSING PRAYERS")))
            onView(withId(R.id.prayerName)).check(matches(withText("Hail, Holy Queen")))
            Screenshots.take("10_closing_hail_holy_queen")
            nextTimes(2)
            onView(withId(R.id.nextButton)).check(matches(withText("Finish")))
            next()

            onView(withText("Rosary complete")).inRoot(isDialog()).check(matches(isDisplayed()))
            onView(withText(containsString("another day's mysteries"))).inRoot(isDialog())
                .check(matches(isDisplayed()))
            Screenshots.take("11_rosary_complete_another_day")
            onView(withText("Yes")).inRoot(isDialog()).perform(click())

            // Only the sets not prayed yet are offered
            onView(withText(MysterySet.SORROWFUL.displayName)).inRoot(isDialog()).check(matches(isDisplayed()))
            onView(withText(MysterySet.GLORIOUS.displayName)).inRoot(isDialog()).check(matches(isDisplayed()))
            Screenshots.take("12_choose_next_mysteries")
            onView(withText(MysterySet.LUMINOUS.displayName)).inRoot(isDialog()).perform(click())

            // The new set starts straight at its first mystery (no opening prayers again)
            onView(withId(R.id.stageText)).check(matches(withText("DECADE 1 OF 5")))
            onView(withId(R.id.mysteryTitle)).check(matches(withText(MysterySet.LUMINOUS.mysteries[0].title)))
            onView(withId(R.id.prayerName)).check(matches(withText("First Luminous Mystery")))
            Screenshots.take("13_luminous_continues")

            Thread.sleep(500)
            assertEquals(Lifecycle.State.DESTROYED, scenario.state)
        }
    }

    @Test
    fun answeringNoAtTheEndClosesTheRosary() {
        val intent = PrayerActivity.intent(
            ApplicationProvider.getApplicationContext(), MysterySet.GLORIOUS, Lang.EN, skipOpening = true,
        )
        ActivityScenario.launch<PrayerActivity>(intent).use { scenario ->
            onView(withId(R.id.prayerName)).check(matches(withText("First Glorious Mystery")))
            nextTimes(73) // every prayer, the last tap finishes
            onView(withText("Rosary complete")).inRoot(isDialog()).check(matches(isDisplayed()))
            onView(withText("No")).inRoot(isDialog()).perform(click())
            Thread.sleep(500)
            assertEquals(Lifecycle.State.DESTROYED, scenario.state)
        }
    }

    @Test
    fun akhandaJapamalaCountsFiftyAndAlerts() {
        val intent = PrayerActivity.intent(
            ApplicationProvider.getApplicationContext(), MysterySet.SORROWFUL, Lang.EN,
            hailMarysPerDecade = RosarySequence.AKHANDA, skipOpening = true,
        )
        ActivityScenario.launch<PrayerActivity>(intent).use {
            nextTimes(2) // announcement, Our Father
            for (i in 1..50) {
                onView(withId(R.id.counterText)).check(matches(withText("Hail Mary $i of 50")))
                if (i == 23) Screenshots.take("14_akhanda_23_of_50")
                if (i < 50) onView(withId(R.id.alertBanner)).check(matches(not(isDisplayed())))
                next()
            }
            onView(withId(R.id.alertBanner))
                .check(matches(isDisplayed()))
                .check(matches(withText(containsString("50 Hail Marys"))))
                .check(matches(withText(containsString("First Sorrowful Mystery complete"))))
            onView(withId(R.id.prayerName)).check(matches(withText("Glory Be")))
            onView(withId(R.id.counterText)).check(matches(withText("50 of 50 Hail Marys")))
            Screenshots.take("15_akhanda_fifty_alert")
        }
    }

    @Test
    fun malayalamCanBeChosenOnTheHomeScreen() {
        val today = MysterySet.forToday()
        ActivityScenario.launch(MainActivity::class.java).use {
            openTab(R.id.nav_settings)
            onView(withId(R.id.langMalayalam)).perform(click())
            Screenshots.take("16a_settings_malayalam")
            openTab(R.id.nav_today)
            onView(withId(R.id.riteSeason)).check(matches(withText(containsString("സീറോ-മലബാർ"))))
            Screenshots.take("16b_today_malayalam")
            openTab(R.id.nav_rosary)
            onView(withId(R.id.setLabel)).check(matches(withText("ഇന്നത്തെ രഹസ്യങ്ങൾ")))
            onView(withId(R.id.setName)).check(matches(withText(today.displayName(Lang.ML))))
            onView(withId(R.id.startButton)).check(matches(withText("ജപമാല ആരംഭിക്കുക")))
            Screenshots.take("16_home_malayalam")
            onView(withId(R.id.akhandaSwitch)).perform(click())
            Screenshots.take("17_home_akhanda_on")
            onView(withId(R.id.startButton)).perform(scrollTo(), click())

            onView(withId(R.id.stageText)).check(matches(withText("ആരംഭ പ്രാർത്ഥനകൾ")))
            onView(withId(R.id.prayerName)).check(matches(withText("കുരിശുവര")))
            Screenshots.take("18_prayer_malayalam")
            nextTimes(9) // 7 opening prayers, announcement, Our Father
            onView(withId(R.id.counterText)).check(matches(withText("നന്മ നിറഞ്ഞ മറിയമേ 1 / 50")))
            Screenshots.take("19_malayalam_akhanda_hail_mary")
        }
    }

    @Test
    fun endButtonAsksBeforeLeaving() {
        val intent = Intent(ApplicationProvider.getApplicationContext(), PrayerActivity::class.java)
            .putExtra(PrayerActivity.EXTRA_SET, MysterySet.SORROWFUL.name)
        ActivityScenario.launch<PrayerActivity>(intent).use {
            nextTimes(2)
            onView(withId(R.id.closeButton)).perform(click())
            onView(withText("End the Rosary?")).inRoot(isDialog()).check(matches(isDisplayed()))
            Screenshots.take("20_end_confirmation")
            onView(withText("Keep praying")).inRoot(isDialog()).perform(click())
            onView(withId(R.id.prayerName)).check(matches(withText("Our Father")))
        }
    }

    @Test
    fun listenButtonTurnsVoiceOnAndOff() {
        val intent = Intent(ApplicationProvider.getApplicationContext(), PrayerActivity::class.java)
            .putExtra(PrayerActivity.EXTRA_SET, MysterySet.GLORIOUS.name)
        ActivityScenario.launch<PrayerActivity>(intent).use { scenario ->
            onView(withId(R.id.micButton)).check(matches(withText("Listen"))).perform(click())
            onView(withId(R.id.micButton)).check(matches(withText("Stop")))
            onView(withId(R.id.heardText)).check(matches(isDisplayed()))
            Thread.sleep(8000) // first run unpacks the speech model
            Screenshots.take("21_listening") // shows "Listening…" or the voice error
            // The CI emulator may have no microphone, in which case listening already stopped.
            var stillOn = false
            scenario.onActivity { a ->
                stillOn = a.findViewById<android.widget.Button>(R.id.micButton).text == "Stop"
            }
            if (stillOn) onView(withId(R.id.micButton)).perform(click())
            onView(withId(R.id.micButton)).check(matches(withText("Listen")))
            // Tapping Next still works with voice off
            next()
            onView(withId(R.id.prayerName)).check(matches(withText("Apostles' Creed")))
        }
    }

    @Test
    fun autosaveAndResumeRestoresPrayerPlace() {
        val intent = Intent(ApplicationProvider.getApplicationContext(), PrayerActivity::class.java)
            .putExtra(PrayerActivity.EXTRA_SET, MysterySet.JOYFUL.name)
        ActivityScenario.launch<PrayerActivity>(intent).use {
            nextTimes(3) // Sign of Cross, Creed, Our Father -> Hail Mary 1 of 3
            onView(withId(R.id.counterText)).check(matches(withText("Hail Mary 1 of 3")))
            onView(withId(R.id.closeButton)).perform(click())
            onView(withText("End")).inRoot(isDialog()).perform(click())
        }

        ActivityScenario.launch(MainActivity::class.java).use {
            openTab(R.id.nav_rosary)
            onView(withId(R.id.resumeCard)).perform(scrollTo()).check(matches(isDisplayed()))
            onView(withId(R.id.resumeButton)).perform(scrollTo(), click())
            onView(withId(R.id.counterText)).check(matches(withText("Hail Mary 1 of 3")))
        }
    }

    @Test
    fun bibleTabListsCatholicBooks() {
        ActivityScenario.launch(MainActivity::class.java).use {
            openTab(R.id.nav_bible)
            onView(withId(R.id.bibleTitle)).check(matches(isDisplayed()))
            Thread.sleep(2500) // BibleRepository loads and parses the 73-book asset on a background thread
            onView(withText("Genesis")).perform(scrollTo()).check(matches(isDisplayed()))
            onView(withId(R.id.filterDeut)).perform(scrollTo(), click())
            onView(withText("Tobias")).perform(scrollTo()).check(matches(isDisplayed()))
            Screenshots.take("22_bible_deuterocanon")
        }
    }
}
