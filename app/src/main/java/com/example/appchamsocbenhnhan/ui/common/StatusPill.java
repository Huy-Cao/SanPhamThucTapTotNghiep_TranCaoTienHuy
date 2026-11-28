package com.example.appchamsocbenhnhan.ui.common;

import android.content.res.ColorStateList;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.domain.model.AssignmentStatus;
import com.example.appchamsocbenhnhan.domain.model.ConditionCode;
import com.example.appchamsocbenhnhan.domain.model.IncidentStatus;
import com.example.appchamsocbenhnhan.domain.model.Severity;
import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;

public final class StatusPill {

    private StatusPill() {
    }

    public static void apply(TextView pill, ShiftStatus status) {
        if (status == null) {
            pill.setVisibility(TextView.GONE);
            return;
        }
        pill.setVisibility(TextView.VISIBLE);
        pill.setText(status.label());
        switch (status) {
            case CREATED:
            case ASSIGNED:
                paint(pill, R.color.status_assigned, R.color.status_assigned_bg,
                        R.drawable.ic_clock);
                break;
            case ACCEPTED:
                paint(pill, R.color.status_accepted, R.color.status_accepted_bg,
                        R.drawable.ic_check);
                break;
            case IN_PROGRESS:
                paint(pill, R.color.status_in_progress, R.color.status_in_progress_bg,
                        R.drawable.ic_play);
                break;
            case COMPLETED:
                paint(pill, R.color.status_completed, R.color.status_completed_bg,
                        R.drawable.ic_check_circle);
                break;
            default:
                paint(pill, R.color.status_cancelled, R.color.status_cancelled_bg,
                        R.drawable.ic_block);
        }
    }

    public static void apply(TextView pill, ConditionCode condition) {
        if (condition == null) {
            pill.setVisibility(TextView.GONE);
            return;
        }
        pill.setVisibility(TextView.VISIBLE);
        pill.setText(condition.label());
        switch (condition) {
            case IMPROVED:
                paint(pill, R.color.condition_improved, R.color.condition_improved_bg,
                        R.drawable.ic_trending);
                break;
            case WORSE:
                paint(pill, R.color.condition_worse, R.color.condition_worse_bg,
                        R.drawable.ic_warning);
                break;
            case CRITICAL:
                paint(pill, R.color.condition_critical, R.color.condition_critical_bg,
                        R.drawable.ic_warning);
                break;
            default:
                paint(pill, R.color.condition_stable, R.color.condition_stable_bg,
                        R.drawable.ic_check_circle);
        }
    }

    public static void apply(TextView pill, Severity severity) {
        if (severity == null) {
            pill.setVisibility(TextView.GONE);
            return;
        }
        pill.setVisibility(TextView.VISIBLE);
        pill.setText(severity.label());
        switch (severity) {
            case LOW:
                paint(pill, R.color.severity_low, R.color.severity_low_bg,
                        R.drawable.ic_info);
                break;
            case MEDIUM:
                paint(pill, R.color.severity_medium, R.color.severity_medium_bg,
                        R.drawable.ic_warning);
                break;
            case HIGH:
                paint(pill, R.color.severity_high, R.color.severity_high_bg,
                        R.drawable.ic_warning);
                break;
            default:
                paint(pill, R.color.severity_critical, R.color.severity_critical_bg,
                        R.drawable.ic_warning);
        }
    }

    public static void apply(TextView pill, IncidentStatus status) {
        if (status == null) {
            pill.setVisibility(TextView.GONE);
            return;
        }
        pill.setVisibility(TextView.VISIBLE);
        pill.setText(status.label());
        switch (status) {
            case OPEN:
                paint(pill, R.color.status_assigned, R.color.status_assigned_bg,
                        R.drawable.ic_clock);
                break;
            case INVESTIGATING:
                paint(pill, R.color.status_accepted, R.color.status_accepted_bg,
                        R.drawable.ic_search);
                break;
            case RESOLVED:
                paint(pill, R.color.status_completed, R.color.status_completed_bg,
                        R.drawable.ic_check_circle);
                break;
            default:
                paint(pill, R.color.status_cancelled, R.color.status_cancelled_bg,
                        R.drawable.ic_check);
        }
    }

    public static void apply(TextView pill, AssignmentStatus status) {
        if (status == null) {
            pill.setVisibility(TextView.GONE);
            return;
        }
        pill.setVisibility(TextView.VISIBLE);
        pill.setText(status.label());
        if (status == AssignmentStatus.ACCEPTED) {
            paint(pill, R.color.status_accepted, R.color.status_accepted_bg,
                    R.drawable.ic_check);
        } else if (status == AssignmentStatus.PENDING) {
            paint(pill, R.color.status_assigned, R.color.status_assigned_bg,
                    R.drawable.ic_clock);
        } else {
            paint(pill, R.color.status_cancelled, R.color.status_cancelled_bg,
                    R.drawable.ic_block);
        }
    }

    private static void paint(TextView pill, int textColorRes, int bgColorRes, int iconRes) {
        int fg = ContextCompat.getColor(pill.getContext(), textColorRes);
        pill.setTextColor(fg);
        pill.setBackgroundTintList(ColorStateList.valueOf(
                ContextCompat.getColor(pill.getContext(), bgColorRes)));
        pill.setCompoundDrawablesRelativeWithIntrinsicBounds(iconRes, 0, 0, 0);
        androidx.core.widget.TextViewCompat.setCompoundDrawableTintList(
                pill, ColorStateList.valueOf(fg));
    }
}
