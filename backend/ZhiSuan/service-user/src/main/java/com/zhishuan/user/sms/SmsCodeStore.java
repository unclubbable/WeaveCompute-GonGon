package com.zhishuan.user.sms;

/**
 * 本机未装 Redis 时用内存存验证码；以后接 Redis 再换实现即可。
 */
public interface SmsCodeStore {

    void save(String phone, String code, int ttlSeconds);

    String get(String phone);

    void remove(String phone);

    boolean tooFrequent(String phone, int intervalSeconds);

    void markSent(String phone, int intervalSeconds);
}
