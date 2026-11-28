package com.example.appchamsocbenhnhan.api;

import com.example.appchamsocbenhnhan.data.model.SessionUser;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class TokenStore {

    public static final Duration TTL = Duration.ofHours(8);

    public static final int MAX_SESSIONS_PER_USER = 3;

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();

    public static final class Entry {
        public final SessionUser user;
        public final Instant issuedAt;
        public volatile Instant expiresAt;

        Entry(SessionUser user, Instant issuedAt, Instant expiresAt) {
            this.user = user;
            this.issuedAt = issuedAt;
            this.expiresAt = expiresAt;
        }
    }

    private final Map<String, Entry> tokens = new ConcurrentHashMap<>();

    public String issue(SessionUser user) {
        if (user == null) {
            throw new IllegalArgumentException("Khong the cap ma phien cho nguoi dung rong");
        }
        enforceSessionLimit(user.userId);

        byte[] raw = new byte[32];
        RANDOM.nextBytes(raw);
        String token = B64.encodeToString(raw);

        Instant now = Instant.now();
        tokens.put(token, new Entry(user, now, now.plus(TTL)));
        return token;
    }

    public SessionUser resolve(String token) {
        if (token == null || token.isEmpty()) {
            return null;
        }
        Entry e = tokens.get(token);
        if (e == null) {
            return null;
        }
        if (Instant.now().isAfter(e.expiresAt)) {

            tokens.remove(token);
            return null;
        }
        return e.user;
    }

    public void touch(String token) {
        Entry e = tokens.get(token);
        if (e == null) {
            return;
        }
        Instant hardLimit = e.issuedAt.plus(Duration.ofHours(24));
        Instant extended = Instant.now().plus(TTL);
        e.expiresAt = extended.isAfter(hardLimit) ? hardLimit : extended;
    }

    public void revoke(String token) {
        if (token != null) {
            tokens.remove(token);
        }
    }

    public int revokeAllOf(long userId) {
        int n = 0;
        for (Iterator<Map.Entry<String, Entry>> it = tokens.entrySet().iterator();
             it.hasNext(); ) {
            if (it.next().getValue().user.userId == userId) {
                it.remove();
                n++;
            }
        }
        return n;
    }

    public int activeCount() {
        purgeExpired();
        return tokens.size();
    }

    public int activeCountOf(long userId) {
        purgeExpired();
        int n = 0;
        for (Entry e : tokens.values()) {
            if (e.user.userId == userId) {
                n++;
            }
        }
        return n;
    }

    public void purgeExpired() {
        Instant now = Instant.now();
        tokens.entrySet().removeIf(x -> now.isAfter(x.getValue().expiresAt));
    }

    private void enforceSessionLimit(long userId) {
        purgeExpired();
        while (activeCountOf(userId) >= MAX_SESSIONS_PER_USER) {
            String oldest = null;
            Instant oldestAt = null;
            for (Map.Entry<String, Entry> x : tokens.entrySet()) {
                if (x.getValue().user.userId != userId) {
                    continue;
                }
                if (oldestAt == null || x.getValue().issuedAt.isBefore(oldestAt)) {
                    oldestAt = x.getValue().issuedAt;
                    oldest = x.getKey();
                }
            }
            if (oldest == null) {
                return;
            }
            tokens.remove(oldest);
        }
    }
}
