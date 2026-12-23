package com.holyrosary.app

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView

/** The app's home: Today, Rosary, Prayers and Settings tabs. */
class MainActivity : AppCompatActivity() {

    private lateinit var nav: BottomNavigationView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        nav = findViewById(R.id.bottomNav)
        SeasonTheme.today(this).apply(this, nav)
        applyTabTitles()
        nav.setOnItemSelectedListener { item ->
            show(item.itemId)
            true
        }
        if (savedInstanceState == null) {
            nav.selectedItemId = intent.getIntExtra(EXTRA_TAB, R.id.nav_today)
        }
        RosaryReminder.schedule(this)
        askForNotifications()
        if (CloudSync.currentUser(this) != null) {
            CloudSync.sync(this) { res ->
                if (res.isSuccess && !isFinishing && !isDestroyed) {
                    val lang = Settings.lang(this)
                    supportFragmentManager.fragments.forEach { f ->
                        f.view?.let { v ->
                            RosaryResumeCard.bind(v, lang)
                            if (v.findViewById<android.view.View>(R.id.prayerRecordCard) != null) {
                                PrayerRecordCard.bind(v, lang)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun applyTabTitles() {
        val ui = Ui.of(Settings.lang(this))
        nav.menu.findItem(R.id.nav_today).title = ui.tabToday
        nav.menu.findItem(R.id.nav_rosary).title = ui.tabRosary
        nav.menu.findItem(R.id.nav_bible).title = ui.tabBible
        nav.menu.findItem(R.id.nav_prayers).title = ui.tabPrayers
        nav.menu.findItem(R.id.nav_settings).title = ui.tabSettings
    }

    private fun show(itemId: Int) {
        val tag = "tab_$itemId"
        if (supportFragmentManager.findFragmentByTag(tag)?.isVisible == true) return
        val fragment: Fragment = when (itemId) {
            R.id.nav_rosary -> RosaryFragment()
            R.id.nav_bible -> BibleFragment()
            R.id.nav_prayers -> PrayersFragment()
            R.id.nav_settings -> SettingsFragment()
            else -> TodayFragment()
        }
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment, tag)
            .commitNow()
    }

    /** Switches to another tab (used by the "View All" links). */
    fun selectTab(itemId: Int) {
        nav.selectedItemId = itemId
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        intent.getIntExtra(EXTRA_TAB, 0).takeIf { it != 0 }?.let { selectTab(it) }
    }

    /** Android 13 and later ask before an app may post notifications (once, if the reminder is on). */
    fun askForNotifications() {
        if (android.os.Build.VERSION.SDK_INT < 33 || !RosaryReminder.enabled(this)) return
        val permission = android.Manifest.permission.POST_NOTIFICATIONS
        if (checkSelfPermission(permission) == android.content.pm.PackageManager.PERMISSION_GRANTED) return
        val prefs = getSharedPreferences("rosary_reminder", MODE_PRIVATE)
        if (prefs.getBoolean("asked", false)) return
        prefs.edit().putBoolean("asked", true).apply()
        requestPermissions(arrayOf(permission), 7)
    }

    /** Called when the language changes: redraw everything in the new language. */
    fun languageChanged() {
        recreate()
    }

    companion object {
        const val EXTRA_TAB = "tab"
    }
}
