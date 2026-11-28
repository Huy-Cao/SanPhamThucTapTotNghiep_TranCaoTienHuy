package com.example.appchamsocbenhnhan.data.model;

public class GeoPoint {

    public Double latitude;
    public Double longitude;

    public Integer accuracyM;

    public boolean mocked;

    public GeoPoint() {
    }

    public GeoPoint(Double latitude, Double longitude, Integer accuracyM) {
        this.latitude = latitude;
        this.longitude = longitude;
        this.accuracyM = accuracyM;
    }

    public GeoPoint(Double latitude, Double longitude, Integer accuracyM, boolean mocked) {
        this(latitude, longitude, accuracyM);
        this.mocked = mocked;
    }

    public boolean hasCoords() {
        return com.example.appchamsocbenhnhan.core.util.Geo.isValid(latitude, longitude);
    }
}
