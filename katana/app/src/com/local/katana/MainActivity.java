// Asks for coarse location, then "Allow all the time" so WeatherJob can refresh coordinates in the background; caches a first fix and starts the job.
package com.local.katana;
import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.widget.TextView;
public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        TextView tv = new TextView(this);
        tv.setPadding(48, 96, 48, 48); tv.setTextSize(16);
        tv.setText("Katana theme\n\nUpdating temperature from your approximate location every 30 minutes. Choose \"Allow all the time\" so it follows you without opening the app.\n\nIcon pack: open Nova Settings > Look & feel > Icon style > Icon theme and pick Katana Theme.");
        setContentView(tv);
        if (granted(Manifest.permission.ACCESS_COARSE_LOCATION)) onCoarse();
        else requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
    }
    @Override public void onRequestPermissionsResult(int r, String[] p, int[] g) {
        if (r == 1 && g.length > 0 && g[0] == PackageManager.PERMISSION_GRANTED) onCoarse();
    }
    private boolean granted(String p) { return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }
    private void onCoarse() {
        WeatherJob.schedule(this); // job picks up a location later even if there is no fix yet
        locate();
        // Android only allows background location as a separate second request (opens the settings page). Ask once, so a "while using" choice is respected.
        android.content.SharedPreferences sp = getSharedPreferences("w", 0);
        if (!granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION) && !sp.getBoolean("askedBg", false)) {
            sp.edit().putBoolean("askedBg", true).apply();
            requestPermissions(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION}, 2);
        }
    }
    private void locate() {
        Location best = WeatherJob.lastKnown(this);
        if (best != null) save(best);
        else getSystemService(LocationManager.class).getCurrentLocation(LocationManager.NETWORK_PROVIDER, null, getMainExecutor(), l -> { if (l != null) save(l); });
    }
    private void save(Location l) {
        WeatherJob.saveCoords(this, l);
        WeatherJob.schedule(this);
    }
}
