package com.zhishuan.model.security;

/**
 * model 管理接口路径 → 菜单/写按钮权限映射（注解未标时的兜底）。
 */
final class AdminPathPerm {

    private AdminPathPerm() {
    }

    static String menuOf(String uri) {
        if (uri == null) {
            return "menu:model";
        }
        if (uri.contains("/catalog")) {
            return "menu:model:catalog";
        }
        if (uri.contains("/channel")) {
            return "menu:model:channels";
        }
        if (uri.contains("/contract") || uri.contains("/files") || uri.contains("/providers")) {
            return "menu:model:contracts";
        }
        if (uri.contains("/keys")) {
            return "menu:model";
        }
        return "menu:model";
    }

    static String writeBtnOf(String uri) {
        if (uri == null) {
            return "";
        }
        if (uri.contains("/catalog")) {
            return "btn:model:catalog:edit";
        }
        if (uri.contains("/channel")) {
            return "btn:model:channel:edit";
        }
        if (uri.contains("/contract") || uri.contains("/files") || uri.contains("/providers")) {
            return "btn:model:contract:edit";
        }
        return "";
    }
}
