package com.example.appchamsocbenhnhan.core.platform;

import com.example.appchamsocbenhnhan.data.model.GeoPoint;

public interface LocationPort {

    GeoPoint current();

    boolean hasPermission();
}
