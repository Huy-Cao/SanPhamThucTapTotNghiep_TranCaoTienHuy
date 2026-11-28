package com.example.appchamsocbenhnhan.domain;

public final class Rules {

    private Rules() {
    }

    public static final int CHECK_IN_EARLIEST_MINUTES = 30;

    public static final int CHECK_IN_LATEST_MINUTES = 120;

    public static final int CHECK_OUT_REVIEW_MINUTES = 120;

    public static final int SHIFT_MAX_REASONABLE_HOURS = 16;

    public static final int VISIT_RADIUS_METERS = 150;

    public static final int GPS_MAX_ACCURACY_METERS = 100;

    public static final int CLOCK_TOLERANCE_SECONDS = 120;

    public static final int CLOCK_SKEW_REVIEW_SECONDS = 15 * 60;

    public static final int OFFLINE_MAX_AGE_HOURS = 48;

    public static final double CAPTURE_MANUAL_RATE_WARNING = 0.20;

    public static final int DEVICE_READING_MAX_AGE_MINUTES = 120;

    public static final int VOICE_MIN_LENGTH = 10;

    public static final int MIN_REST_HOURS_BETWEEN_SHIFTS = 8;

    public static final double MAX_HOURS_PER_DAY_WARNING = 8.0;

    public static final int MAX_SHIFT_HOURS = 12;

    public static final int MIN_SHIFT_MINUTES = 30;

    public static final int MAX_BULK_SHIFTS = 200;

    public static final int LOGIN_MAX_ATTEMPTS = 5;
    public static final int LOGIN_LOCK_MINUTES = 15;

    public static final int CERT_EXPIRY_WARNING_DAYS = 30;

    public static final int ASSESSMENT_REVIEW_DAYS = 30;

    public static final int INCIDENT_MAX_BACKDATE_DAYS = 30;

    public static final int LEAVE_MAX_BACKDATE_DAYS = 7;

    public static final int LEAVE_MAX_DAYS = 90;

    public static final int LEAVE_NOTICE_DAYS = 3;

    public static final int MAX_PENDING_CLAIMS = 5;

    public static final int MIN_REASON_LENGTH = 10;

    public static final int OVERTIME_WEEKLY_THRESHOLD_HOURS = 40;

    public static final double OVERTIME_MULTIPLIER = 1.5;

    public static final int TIMESHEET_VARIANCE_MINUTES = 30;

    public static final int MED_RECORD_TOLERANCE_MINUTES = 120;

    public static final int MAX_REMINDERS_PER_DAY = 5;

    public static final int QUIET_HOURS_FROM = 21;

    public static final int QUIET_HOURS_TO = 7;

    public static final int REMIND_UNCONFIRMED_HOURS = 24;

    public static final int REMIND_UPCOMING_HOURS = 12;

    public static final int FEEDBACK_WINDOW_DAYS = 14;

    public static final int FEEDBACK_EDIT_HOURS = 24;

    public static final int MIN_RATINGS_TO_PUBLISH = 5;

    public static final int VITAL_HISTORY_SIZE = 12;

    public static final int VITAL_WINDOW_SIZE = 3;

    public static final int VITAL_BASELINE_MIN = 3;

    public static final int SBP_TREND_DELTA = 20;

    public static final int SBP_URGENT_HIGH = 180;
    public static final int SBP_URGENT_LOW = 90;
    public static final double TEMP_FEVER = 38.0;
    public static final int PULSE_HIGH = 120;
    public static final int PULSE_LOW = 50;

    public static final int FALL_HISTORY_DAYS = 90;

    public static final int FALL_POINTS_PER_INCIDENT = 3;

    public static final int POLYPHARMACY_THRESHOLD = 5;
    public static final int POLYPHARMACY_POINTS = 2;

    public static final int FALL_AGE_THRESHOLD = 80;
    public static final int FALL_AGE_POINTS = 1;

    public static final int SUGGEST_PER_PAST_SHIFT = 8;

    public static final int SUGGEST_CONTINUITY_CAP = 40;

    public static final int SUGGEST_PREFERRED = 25;
    public static final int SUGGEST_IN_AVAILABILITY = 15;
    public static final int SUGGEST_CERT_VALID = 10;
    public static final int SUGGEST_SHORT_REST_PENALTY = 20;
    public static final int SUGGEST_HIGH_LOAD_PENALTY = 15;

    public static final int MAX_HOURS_PER_WEEK = 40;
}
