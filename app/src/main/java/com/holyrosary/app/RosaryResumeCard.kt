package com.holyrosary.app

import android.view.View
import android.widget.Button
import android.widget.TextView

/** Binds the autosaved Rosary resume card (view_resume_rosary.xml). */
object RosaryResumeCard {

    fun bind(root: View, lang: Lang) {
        val card = root.findViewById<View>(R.id.resumeCard) ?: return
        val context = root.context
        val saved = RosaryProgress.load(context)
        if (saved == null) {
            card.visibility = View.GONE
            return
        }
        val ui = Ui.of(lang)
        card.visibility = View.VISIBLE
        root.findViewById<TextView>(R.id.resumeKicker).text = ui.resumeRosaryTitle
        root.findViewById<TextView>(R.id.resumeSet).text = saved.set.displayName(lang)
        root.findViewById<TextView>(R.id.resumeDetail).text = RosaryProgress.describe(saved, lang)

        val steps = RosarySequence.build(
            saved.set,
            lang,
            saved.hailMarysPerDecade,
            includeOpening = !saved.skipOpening,
        )
        val pct = (((saved.stepIndex + 1) * 100) / steps.size.coerceAtLeast(1)).coerceIn(1, 100)
        root.findViewById<com.google.android.material.progressindicator.LinearProgressIndicator>(R.id.resumeProgress)
            ?.setProgressCompat(pct, false)

        root.findViewById<Button>(R.id.resumeButton).apply {
            text = ui.resumeRosary
            setOnClickListener {
                context.startActivity(RosaryProgress.resumeIntent(context, saved, langOverride = lang))
            }
        }
        root.findViewById<Button>(R.id.discardResumeButton).apply {
            text = ui.discard
            setOnClickListener {
                RosaryProgress.clear(context)
                card.visibility = View.GONE
            }
        }
    }
}
