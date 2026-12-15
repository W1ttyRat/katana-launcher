// Grabs coarse location once (foreground, no background-location permission needed), caches it, and triggers a weather refresh.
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
        tv.setText("Katana theme\n\nUpdating temperature from your approximate location.\n\nIcon pack: open Nova Settings > Look & feel > Icon style > Icon theme and pick Katana Theme.");
        setContentView(tv);
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) locate();
        else requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
    }
    @Override public void onRequestPermissionsResult(int r, String[] p, int[] g) {
        if (g.length > 0 && g[0] == PackageManager.PERMISSION_GRANTED) locate();
    }
    private void locate() {
        LocationManager lm = getSystemService(LocationManager.class);
        Location best = null;
        for (String p : lm.getProviders(true)) { Location l = lm.getLastKnownLocation(p); if (l != null && (best == null || l.getTime() > best.getTime())) best = l; }
        if (best != null) save(best);
        else lm.getCurrentLocation(LocationManager.NETWORK_PROVIDER, null, getMainExecutor(), l -> { if (l != null) save(l); });
    }
    private void save(Location l) {
        getSharedPreferences("w", 0).edit().putString("lat", String.valueOf(l.getLatitude())).putString("lon", String.valueOf(l.getLongitude())).apply();
        WeatherJob.schedule(this);
    }
}