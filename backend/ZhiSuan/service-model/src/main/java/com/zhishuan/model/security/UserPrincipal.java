package com.zhishuan.model.security;

public class UserPrincipal {

    public static final String REQUEST_ATTR = "userPrincipal";

    private final long userId;
    private final String phone;

    public UserPrincipal(long userId, String phone) {
        this.userId = userId;
        this.phone = phone;
    }

    public long getUserId() {
        return userId;
    }

    public String getPhone() {
        return phone;
    }
}
