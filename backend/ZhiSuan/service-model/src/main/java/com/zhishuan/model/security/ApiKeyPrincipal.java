package com.zhishuan.model.security;

public class ApiKeyPrincipal {

    public static final String REQUEST_ATTR = "apiKeyPrincipal";

    private final long userId;
    private final long keyId;
    private final String keyPrefix;

    public ApiKeyPrincipal(long userId, long keyId, String keyPrefix) {
        this.userId = userId;
        this.keyId = keyId;
        this.keyPrefix = keyPrefix;
    }

    public long getUserId() {
        return userId;
    }

    public long getKeyId() {
        return keyId;
    }

    public String getKeyPrefix() {
        return keyPrefix;
    }
}
