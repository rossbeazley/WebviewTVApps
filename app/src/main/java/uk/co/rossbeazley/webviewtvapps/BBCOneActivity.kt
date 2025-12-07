package uk.co.rossbeazley.webviewtvapps

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Bitmap.Config.*
import android.graphics.Bitmap.createBitmap
import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import android.view.KeyEvent.ACTION_DOWN
import android.view.KeyEvent.ACTION_UP
import android.view.KeyEvent.KEYCODE_BACK
import android.view.SurfaceView
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.webkit.*


open class BBCOneActivity : MainActivity() {
    override fun launchUrl(): String = "https://www.live.bbctvapps.co.uk/tap/telly/iplayer/playback/bbc_one_north_west?position=live#TVLicenceContinue"
}
