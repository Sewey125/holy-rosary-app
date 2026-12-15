package com.holyrosary.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/** Shows one prayer from the prayer book. */
class PrayerTextActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_prayer_text)
        val lang = Settings.lang(this)
        val prayer = PrayerBook.byId(intent.getStringExtra(EXTRA_ID) ?: PrayerBook.ALL.first().id)
        findViewById<TextView>(R.id.prayerTitle).text = prayer.name(lang)
        findViewById<TextView>(R.id.prayerBody).text = prayer.text(lang)
        if (!prayer.hasText(lang)) {
            findViewById<TextView>(R.id.prayerNote).apply {
                visibility = View.VISIBLE
                text = Ui.of(lang).englishOnly
            }
        }
        findViewById<Button>(R.id.backButton).setOnClickListener { finish() }
        if (prayer.id == "rosary") {
            findViewById<Button>(R.id.beginRosaryButton).apply {
                visibility = View.VISIBLE
                text = Ui.of(lang).begin
                setOnClickListener {
                    val perDecade = if (Settings.akhanda(context)) RosarySequence.AKHANDA else RosarySequence.STANDARD
                    startActivity(PrayerActivity.intent(context, MysterySet.forToday(), lang, perDecade))
                }
            }
        }
    }

    companion object {
        private const val EXTRA_ID = "prayer_id"

        fun intent(context: Context, id: String): Intent =
            Intent(context, PrayerTextActivity::class.java).putExtra(EXTRA_ID, id)
    }
}
