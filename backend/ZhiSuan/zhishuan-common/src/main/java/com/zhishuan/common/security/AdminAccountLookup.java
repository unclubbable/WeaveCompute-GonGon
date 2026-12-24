package com.zhishuan.common.security;

import java.util.List;

/**
 * 各服务提供：查 zhishuan_user 侧账号状态、管理角色与权限码。
 * 拦截器本体在 common，查库差异留在业务服务。
 */
public interface AdminAccountLookup {

    Integer findUserStatus(long userId);

    String findPhone(long userId);

    boolean hasAdminRole(long userId);

    List<String> listRoleCodes(long userId);

    List<String> listPermCodes(long userId);
}
