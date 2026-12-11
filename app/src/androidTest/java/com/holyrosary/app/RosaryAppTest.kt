package com.holyrosary.app

import android.content.Intent
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.Visibility
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isEnabled
import androidx.test.espresso.matcher.ViewMatchers.isNotEnabled
import androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.rule.GrantPermissionRule
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.not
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

    private fun next() = onView(withId(R.id.nextButton)).perform(click())

    private fun nextTimes(n: Int) = repeat(n) { next() }

    @Test
    fun homeShowsTodaysMysteries() {
        val today = MysterySet.forToday()
        ActivityScenario.launch(MainActivity::class.java).use {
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
            // Opening prayers
            onView(withId(R.id.stageText)).check(matches(withText("OPENING PRAYERS")))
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
            Screenshots.take("11_rosary_complete")
            onView(withText("Done")).inRoot(isDialog()).perform(click())

            Thread.sleep(500)
            assertEquals(Lifecycle.State.DESTROYED, scenario.state)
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
            Screenshots.take("12_end_confirmation")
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
            Screenshots.take("13_listening") // shows "Listening…" or the voice error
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
}
