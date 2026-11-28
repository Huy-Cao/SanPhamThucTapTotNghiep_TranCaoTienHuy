package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.util.Geo;
import com.example.appchamsocbenhnhan.data.model.GeoPoint;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.model.LocationStatus;

public final class VisitVerification {

    private VisitVerification() {
    }

    public static final class Result {
        public final LocationStatus status;

        public final Integer distanceM;

        Result(LocationStatus status, Integer distanceM) {
            this.status = status;
            this.distanceM = distanceM;
        }

        public boolean needsReview() {
            return status.needsReview();
        }
    }

    public static Result verify(Double patientLat, Double patientLng, GeoPoint at) {
        if (at == null || !at.hasCoords()) {
            return new Result(LocationStatus.NO_LOCATION, null);
        }
        if (at.mocked) {
            return new Result(LocationStatus.MOCKED, distanceOrNull(patientLat, patientLng, at));
        }
        if (!Geo.isValid(patientLat, patientLng)) {
            return new Result(LocationStatus.NO_PATIENT_COORDS, null);
        }

        int distance = Geo.distanceMeters(patientLat, patientLng, at.latitude, at.longitude);

        if (at.accuracyM != null && at.accuracyM > Rules.GPS_MAX_ACCURACY_METERS) {
            return new Result(LocationStatus.LOW_ACCURACY, distance);
        }

        int allowed = Rules.VISIT_RADIUS_METERS
                + (at.accuracyM == null ? 0 : at.accuracyM);

        return distance <= allowed
                ? new Result(LocationStatus.VERIFIED, distance)
                : new Result(LocationStatus.OUT_OF_RANGE, distance);
    }

    private static Integer distanceOrNull(Double lat, Double lng, GeoPoint at) {
        if (!Geo.isValid(lat, lng)) {
            return null;
        }
        return Geo.distanceMeters(lat, lng, at.latitude, at.longitude);
    }

    public static String describe(Result r) {
        if (r.distanceM == null) {
            return r.status.label();
        }
        return r.status.label() + ", cách nhà người bệnh khoảng " + r.distanceM + " mét";
    }
}
