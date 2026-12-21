package com.terence.accessibilitykeeper;
import android.service.quicksettings.*;
public class GuardTile extends TileService{
 @Override public void onStartListening(){Tile t=getQsTile();if(t!=null){t.setState(!KeeperState.enabled(this)?Tile.STATE_UNAVAILABLE:KeeperState.pause(this,"*")>System.currentTimeMillis()?Tile.STATE_INACTIVE:Tile.STATE_ACTIVE);t.updateTile();}}
 @Override public void onClick(){if(KeeperState.enabled(this)){KeeperState.pause(this,"*",KeeperState.pause(this,"*")>System.currentTimeMillis()?0:KeeperState.FOREVER);GuardService.request(this,GuardService.CHECK);}onStartListening();}
}
