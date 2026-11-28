package com.example.appchamsocbenhnhan.core.platform;

import com.example.appchamsocbenhnhan.data.model.VitalMeasurement;

import java.util.List;

public interface VitalDevicePort {

    boolean isReady();

    void read(Listener listener);

    interface Listener {

        void onReadings(List<VitalMeasurement> readings);

        void onError(String reason);
    }
}
