package com.zhishuan.common.security;

/**
 * 可选：无 {@link RequirePerm} 注解时，按 URI 映射菜单/写按钮。
 * model / bill 各自实现；user 可不提供。
 */
public interface AdminPathPermSupport {

    String menuOf(String uri);

    /** 写操作额外按钮码；无则返回空串 */
    String writeBtnOf(String uri);

    /**
     * 是否允许访问该菜单。默认：有细码或有 {@link #parentMenu()}。
     */
    default boolean allowMenu(AdminPrincipal principal, String menu) {
        if (principal.hasPerm(menu)) {
            return true;
        }
        String parent = parentMenu();
        return parent != null && principal.hasPerm(parent);
    }

    /** 父菜单码（如 menu:model）；无则 null */
    default String parentMenu() {
        return null;
    }
}
