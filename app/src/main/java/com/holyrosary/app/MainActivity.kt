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
        SeasonTheme.today(this).apply(this, nav, findViewById(R.id.mainRoot))
        applyTabTitles()
        nav.setOnItemSelectedListener { item ->
            show(item.itemId)
            true
        }
        if (savedInstanceState == null) {
            nav.selectedItemId = R.id.nav_today
        }
    }

    private fun applyTabTitles() {
        val ui = Ui.of(Settings.lang(this))
        nav.menu.findItem(R.id.nav_today).title = ui.tabToday
        nav.menu.findItem(R.id.nav_rosary).title = ui.tabRosary
        nav.menu.findItem(R.id.nav_prayers).title = ui.tabPrayers
        nav.menu.findItem(R.id.nav_settings).title = ui.tabSettings
    }

    private fun show(itemId: Int) {
        val tag = "tab_$itemId"
        if (supportFragmentManager.findFragmentByTag(tag)?.isVisible == true) return
        val fragment: Fragment = when (itemId) {
            R.id.nav_rosary -> RosaryFragment()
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

    /** Called when the language changes: redraw everything in the new language. */
    fun languageChanged() {
        recreate()
    }
}
