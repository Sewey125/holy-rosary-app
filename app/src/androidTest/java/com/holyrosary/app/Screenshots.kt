package com.holyrosary.app

import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry

/** Saves emulator screenshots to /data/local/tmp/shots so the CI job can pull them. */
object Screenshots {
    private const val DIR = "/data/local/tmp/shots"

    fun take(name: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.waitForIdleSync()
        Thread.sleep(600) // let dialogs and progress animations settle
        shell("mkdir -p $DIR")
        shell("screencap -p $DIR/$name.png")
    }

    private fun shell(command: String) {
        val pfd = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        ParcelFileDescriptor.AutoCloseInputStream(pfd).use { it.readBytes() }
    }
}
