package com.icegps.netlinkswitch.tile

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.icegps.netlinkswitch.NetLinkApp
import com.icegps.netlinkswitch.R
import com.icegps.netlinkswitch.logic.LinkKind
import com.icegps.netlinkswitch.net.LinkSnapshot
import com.icegps.netlinkswitch.ui.LaunchActivity
import com.icegps.netlinkswitch.ui.iconFor
import com.icegps.netlinkswitch.ui.linkLabel

class NetLinkTileService : TileService() {
    override fun onStartListening() {
        val app = application as? NetLinkApp ?: return
        render(app.container.links.current)
    }

    override fun onClick() {
        unlockAndRun {
            val intent = Intent(this, LaunchActivity::class.java).setAction(LaunchActivity.ACTION_TOGGLE)
            if (Build.VERSION.SDK_INT >= 34) {
                val pending = PendingIntent.getActivity(
                    this,
                    8,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                startActivityAndCollapse(pending)
            } else {
                @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
                startActivityAndCollapse(intent)
            }
        }
    }

    private fun render(link: LinkSnapshot) {
        val tile = qsTile ?: return
        tile.label = getString(R.string.tile_label)
        tile.subtitle = linkLabel(this, link)
        tile.state = if (link.kind == LinkKind.NONE || link.monitorFailed) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        tile.icon = Icon.createWithResource(this, iconFor(link.kind))
        tile.updateTile()
    }
}
