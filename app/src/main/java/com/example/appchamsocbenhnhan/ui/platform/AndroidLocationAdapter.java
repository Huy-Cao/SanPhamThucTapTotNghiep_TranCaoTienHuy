package com.example.appchamsocbenhnhan.ui.platform;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;

import androidx.core.content.ContextCompat;

import com.example.appchamsocbenhnhan.core.platform.LocationPort;
import com.example.appchamsocbenhnhan.data.model.GeoPoint;

public class AndroidLocationAdapter implements LocationPort {

    private final Context context;

    public AndroidLocationAdapter(Context context) {
        this.context = context.getApplicationContext();
    }

    @Override
    public boolean hasPermission() {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED
            || ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressLint("MissingPermission")
    @Override
    public GeoPoint current() {
        if (!hasPermission()) {
            return null;
        }
        LocationManager lm = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) {
            return null;
        }
        try {
            Location best = newer(
                    lm.getLastKnownLocation(LocationManager.GPS_PROVIDER),
                    lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER));
            if (best == null) {
                return null;
            }
            GeoPoint p = new GeoPoint();
            p.latitude = best.getLatitude();
            p.longitude = best.getLongitude();
            p.accuracyM = best.hasAccuracy() ? Math.round(best.getAccuracy()) : null;
            p.mocked = isMocked(best);
            return p;
        } catch (SecurityException e) {

            return null;
        }
    }

    private static Location newer(Location a, Location b) {
        if (a == null) {
            return b;
        }
        if (b == null) {
            return a;
        }
        return a.getTime() >= b.getTime() ? a : b;
    }

    @SuppressWarnings("deprecation")
    private static boolean isMocked(Location l) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return l.isMock();
        }
        return l.isFromMockProvider();
    }
}
