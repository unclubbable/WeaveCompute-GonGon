package com.zhishuan.common.security;

import java.util.Collections;
import java.util.List;

/**
 * 管理端登录身份。各服务拦截器写入 request，控制器按需取用。
 */
public class AdminPrincipal {

    public static final String REQUEST_ATTR = "adminPrincipal";

    private final long userId;
    private final String phone;
    private final String nickname;
    private final List<String> roles;
    private final List<String> permissions;

    public AdminPrincipal(long userId, String phone) {
        this(userId, phone, null, null, null);
    }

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
        return permCode != null && permissions.contains(permCode);
    }

    /** 拥有任一码即通过 */
    public boolean hasAnyPerm(String... codes) {
        if (codes == null || codes.length == 0) {
            return true;
        }
        for (String code : codes) {
            if (hasPerm(code)) {
                return true;
            }
        }
        return false;
    }

    /** 须同时拥有全部码 */
    public boolean hasAllPerms(String... codes) {
        if (codes == null || codes.length == 0) {
            return true;
        }
        for (String code : codes) {
            if (!hasPerm(code)) {
                return false;
            }
        }
        return true;
    }
}
