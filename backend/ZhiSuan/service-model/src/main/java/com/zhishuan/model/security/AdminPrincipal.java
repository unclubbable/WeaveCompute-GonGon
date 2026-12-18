package com.zhishuan.model.security;

public class AdminPrincipal {

    public static final String REQUEST_ATTR = "adminPrincipal";

    private final long userId;
    private final String phone;

    public AdminPrincipal(long userId, String phone) {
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
