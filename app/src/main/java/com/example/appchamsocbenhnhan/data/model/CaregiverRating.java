package com.example.appchamsocbenhnhan.data.model;

import java.math.BigDecimal;

public class CaregiverRating {

    public long caregiverId;
    public int ratingCount;
    public BigDecimal avgRating;

    public int lowCount;

    public boolean isPublishable(int minCount) {
        return ratingCount >= minCount;
    }
}
