package com.zhishuan.user.web.dto;

import java.util.List;

public class AdminUserItem {

    private Long userId;
    private String phone;
    /** 脱敏手机号，如 150****0419 */
    private String phoneMasked;
    private String nickname;
    private Integer status;
    private Long availableCents;
    private List<String> roles;
    /** yyyy-MM-dd HH:mm:ss，可能为空 */
    private String createdAt;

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

    public String getPhoneMasked() {
        return phoneMasked;
    }

    public void setPhoneMasked(String phoneMasked) {
        this.phoneMasked = phoneMasked;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public Long getAvailableCents() {
        return availableCents;
    }

    public void setAvailableCents(Long availableCents) {
        this.availableCents = availableCents;
    }

    public List<String> getRoles() {
        return roles;
    }

    public void setRoles(List<String> roles) {
        this.roles = roles;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }
}
