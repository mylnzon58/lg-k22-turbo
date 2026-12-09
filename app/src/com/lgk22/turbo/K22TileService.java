package com.lgk22.turbo;

import android.os.Handler;
import android.os.Looper;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;

import java.util.concurrent.Executors;

public class K22TileService extends TileService {

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    public void onStartListening() {
        super.onStartListening();
        Tile t = getQsTile();
        if (t != null) {
            t.setState(Tile.STATE_ACTIVE);
            t.setLabel("K22 Turbo");
            t.updateTile();
        }
    }

    @Override
    public void onClick() {
        super.onClick();
        Tile t = getQsTile();
        if (t != null) {
            t.setLabel("Limpiando...");
            t.updateTile();
        }
        Executors.newSingleThreadExecutor().execute(() -> {
            long before = K22Engine.readMemAndZramKb()[0] / 1024;
            int killed = K22Engine.killBackgroundApps(this, null);
            K22Engine.cleanCachesAndJunk(this);
            K22Engine.applyNative2GbProfile(this, true);
            try { Thread.sleep(350); } catch (InterruptedException ignored) {}
            long[] afterMem = K22Engine.readMemAndZramKb();
            long after = afterMem[0] / 1024;
            long swapMb = afterMem[2] / 1024;
            long diff = after - before;

            mainHandler.post(() -> {
                Tile tile = getQsTile();
                if (tile != null) {
                    tile.setState(Tile.STATE_ACTIVE);
                    tile.setLabel("K22 Turbo");
                    tile.updateTile();
                }
                String msg = "K22 Turbo: " + after + " MB libres"
                        + (diff > 0 ? " (+" + diff + " MB)" : "")
                        + " · zRAM " + swapMb + " MB · " + killed + " proc.";
                Toast.makeText(getApplicationContext(), msg, Toast.LENGTH_SHORT).show();
            });
        });
    }
}

