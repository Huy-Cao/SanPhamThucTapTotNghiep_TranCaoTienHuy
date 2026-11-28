package com.example.appchamsocbenhnhan.data.model;

import java.util.List;

public class AssignmentSuggestion {

    public CaregiverCandidate candidate;
    public int score;

    public List<String> reasons;

    public long caregiverId() {
        return candidate == null || candidate.caregiver == null
                ? 0 : candidate.caregiver.caregiverId;
    }

    public String caregiverName() {
        return candidate == null || candidate.caregiver == null
                ? "" : candidate.caregiver.fullName;
    }
}
