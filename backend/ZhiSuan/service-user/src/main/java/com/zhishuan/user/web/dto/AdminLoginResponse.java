package com.zhishuan.user.web.dto;

import java.util.List;

public class AdminLoginResponse {

    private String token;
    private Long userId;
    private String phone;
    private String nickname;
    private List<String> roles;
    private List<String> permissions;

    public AdminLoginResponse() {
    }

    public AdminLoginResponse(String token, Long userId, String phone, String nickname,
                              List<String> roles, List<String> permissions) {
        this.token = token;
        this.userId = userId;
        this.phone = phone;
        this.nickname = nickname;
        this.roles = roles;
        this.permissions = permissions;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public List<String> getRoles() {
        return roles;
    }

    public void setRoles(List<String> roles) {
        this.roles = roles;
    }

    public List<String> getPermissions() {
        return permissions;
    }

    public void setPermissions(List<String> permissions) {
        this.permissions = permissions;
    }
}
