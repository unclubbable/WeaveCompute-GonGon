package com.zhishuan.user.web.dto;

/**
 * 管理端用户/用户选择器选项（只返回脱敏字段，不含完整手机号与密码哈希）。
 */
public class UserOptionItem {

    private Long userId;
    private String nickname;
    private String phoneLast4;
    private Integer status;

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getPhoneLast4() {
        return phoneLast4;
    }

    public void setPhoneLast4(String phoneLast4) {
        this.phoneLast4 = phoneLast4;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }
}
