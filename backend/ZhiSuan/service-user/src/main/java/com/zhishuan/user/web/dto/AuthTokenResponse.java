package com.zhishuan.user.web.dto;

public class AuthTokenResponse {

    private String token;
    private Long userId;
    private String phone;
    private String nickname;

    public AuthTokenResponse() {
    }

    public AuthTokenResponse(String token, Long userId, String phone, String nickname) {
        this.token = token;
        this.userId = userId;
        this.phone = phone;
        this.nickname = nickname;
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
}
