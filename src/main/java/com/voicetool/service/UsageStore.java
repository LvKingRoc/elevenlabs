package com.voicetool.service;

import java.time.LocalDate;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

@Service
public class UsageStore {

    private static final int DAILY_LIMIT = 5;
    private final ConcurrentHashMap<String, ConcurrentHashMap<String, Integer>> store = new ConcurrentHashMap<>();

    private String dateKey() {
        return LocalDate.now().toString();
    }

    public int getUsed(String ip) {
        var dayMap = store.get(dateKey());
        if (dayMap == null) return 0;
        return dayMap.getOrDefault(ip, 0);
    }

    public int getRemaining(String ip) {
        return Math.max(0, DAILY_LIMIT - getUsed(ip));
    }

    public int getLimit() {
        return DAILY_LIMIT;
    }

    public void increment(String ip) {
        store.computeIfAbsent(dateKey(), k -> new ConcurrentHashMap<>())
             .merge(ip, 1, Integer::sum);
    }
}
