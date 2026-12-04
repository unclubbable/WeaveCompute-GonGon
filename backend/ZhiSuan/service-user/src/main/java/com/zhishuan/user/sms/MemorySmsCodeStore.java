package com.zhishuan.user.sms;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class MemorySmsCodeStore implements SmsCodeStore {

    private static class Entry {
        final String code;
        final long expireAt;

        Entry(String code, long expireAt) {
            this.code = code;
            this.expireAt = expireAt;
        }
    }

    private final Map<String, Entry> codes = new ConcurrentHashMap<String, Entry>();
    private final Map<String, Long> lastSentAt = new ConcurrentHashMap<String, Long>();

    @Override
    public void save(String phone, String code, int ttlSeconds) {
        codes.put(phone, new Entry(code, System.currentTimeMillis() + ttlSeconds * 1000L));
    }

    @Override
    public String get(String phone) {
        Entry entry = codes.get(phone);
        if (entry == null) {
            return null;
        }
        if (System.currentTimeMillis() > entry.expireAt) {
            codes.remove(phone);
            return null;
        }
        return entry.code;
    }

    @Override
    public void remove(String phone) {
        codes.remove(phone);
    }

    @Override
    public boolean tooFrequent(String phone, int intervalSeconds) {
        Long last = lastSentAt.get(phone);
        if (last == null) {
            return false;
        }
        return System.currentTimeMillis() - last < intervalSeconds * 1000L;
    }

    @Override
    public void markSent(String phone, int intervalSeconds) {
        lastSentAt.put(phone, System.currentTimeMillis());
    }
}
