package com.example.appchamsocbenhnhan.data.model;

public class CaregiverCandidate {

    public Caregiver caregiver;

    public boolean hasAllSkills;

    public java.util.List<String> missingSkills;

    public boolean hasConflict;

    public String conflictDetail;

    public boolean statusOk;

    public boolean certificateValid;

    public double hoursThatDay;

    public boolean restTooShort;

    public boolean blockedByPatient;

    public boolean preferredByPatient;

    public boolean onApprovedLeave;

    public String leaveDetail;

    public boolean outsideDeclaredHours;

    public int completedWithPatient;

    public boolean isAssignable() {
        return hasAllSkills && !hasConflict && statusOk
                && !blockedByPatient && !onApprovedLeave;
    }

    public boolean isFamiliar() {
        return completedWithPatient > 0;
    }

    public boolean hasWarning() {
        return isAssignable() && (!certificateValid || restTooShort
                || outsideDeclaredHours || hoursThatDay > 8);
    }
}
