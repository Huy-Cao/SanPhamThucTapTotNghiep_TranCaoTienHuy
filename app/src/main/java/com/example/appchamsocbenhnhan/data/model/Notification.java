package com.example.appchamsocbenhnhan.data.model;

import java.time.LocalDateTime;

public class Notification {

    public long notificationId;

    public long userId;

    public String title;

    public String message;

    public String type;

    public String refEntityType;

    public Long refEntityId;

    public boolean read;

    public LocalDateTime createdAt;
}
