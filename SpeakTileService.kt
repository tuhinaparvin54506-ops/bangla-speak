package com.example.deshkeyboard

import android.content.Intent
import android.service.quicksettings.TileService

class SpeakTileService : TileService() {
    override fun onClick() {
        val intent = Intent(this, ReadClipboardActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivityAndCollapse(intent)
    }
}
