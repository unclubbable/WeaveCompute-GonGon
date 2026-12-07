package com.zhishuan.user.security;

import java.util.Collections;
import java.util.List;

public class AdminPrincipal {

    public static final String REQUEST_ATTR = "adminPrincipal";

    private final long userId;
    private final String phone;
    private final String nickname;
    private final List<String> roles;
    private final List<String> permissions;

    public AdminPrincipal(long userId, String phone, String nickname, List<String> roles, List<String> permissions) {
        this.userId = userId;
        this.phone = phone;
        this.nickname = nickname;
        this.roles = roles == null ? Collections.<String>emptyList() : roles;
        this.permissions = permissions == null ? Collections.<String>emptyList() : permissions;
    }

    public long getUserId() {
        return userId;
    }

    public String getPhone() {
        return phone;
    }

    public String getNickname() {
        return nickname;
    }

    public List<String> getRoles() {
        return roles;
    }

    public List<String> getPermissions() {
        return permissions;
    }

    public boolean hasPerm(String permCode) {
        return permissions.contains(permCode);
    }
}
