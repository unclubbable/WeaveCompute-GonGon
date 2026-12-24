package com.zhishuan.common.security;

/** C/B 用户登录身份（管理端 JWT，非 zs-Key）。 */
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
