package com.holyrosary.app

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment

/** Prayers tab: the prayer book. */
class PrayersFragment : Fragment(R.layout.fragment_prayers) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val context = requireContext()
        val lang = Settings.lang(context)
        val ui = Ui.of(lang)
        view.findViewById<TextView>(R.id.prayersTitle).text = ui.tabPrayers
        val list = view.findViewById<LinearLayout>(R.id.prayerList)
        val inflater = LayoutInflater.from(context)
        PrayerBook.ALL.forEach { prayer ->
            val row = inflater.inflate(R.layout.item_prayer_row, list, false)
            row.findViewById<TextView>(R.id.rowTitle).text = prayer.name(lang)
            row.findViewById<android.widget.ImageView>(R.id.rowIcon).setImageResource(PrayerIcons.of(prayer.id))
            row.findViewById<TextView>(R.id.rowPreview).text =
                (if (prayer.hasText(lang)) "" else ui.englishOnly + " ") +
                    prayer.text(lang).lineSequence().first().removePrefix("V. ")
            row.setOnClickListener { startActivity(PrayerTextActivity.intent(context, prayer.id)) }
            list.addView(row)
        }
    }
}
