package com.zhishuan.model.security;

import com.zhishuan.common.security.AdminPathPermSupport;
import com.zhishuan.common.security.AdminPrincipal;
import org.springframework.stereotype.Component;

@Component
public class ModelAdminPathPermSupport implements AdminPathPermSupport {

    @Override
    public String menuOf(String uri) {
        if (uri == null) {
            return "menu:model";
        }
        // 管理端只读查询：路径权限不写 @RequirePerm，统一走 allowMenu 兼容旧/新菜单码
        if (uri.contains("/admin/chat-round")) {
            return "menu:user:usage";
        }
        if (uri.contains("/admin/key-options")) {
            return "menu:user:key-options";
        }
        // 用户统一 Key 归「用户」模块菜单，接口仍在 model 服务
        if (uri.contains("/admin/keys")) {
            return "menu:user:keys";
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
        return "menu:model";
    }

    @Override
    public String writeBtnOf(String uri) {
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
        if (uri.contains("/admin/keys")) {
            return "btn:user:key:edit";
        }
        return "";
    }

    @Override
    public String parentMenu() {
        return "menu:model";
    }

    @Override
    public boolean allowMenu(AdminPrincipal principal, String menu) {
        if (principal == null || menu == null) {
            return false;
        }
        if (principal.hasPerm(menu)) {
            return true;
        }
        if ("menu:user:keys".equals(menu)) {
            // 只读列表/query：新菜单、旧父权/旧菜单、usage 选择场景、bill 兜底均可
            return principal.hasAnyPerm(
                    "menu:user", "menu:model:keys", "menu:user:usage", "menu:model", "menu:bill"
            );
        }
        if ("menu:user:key-options".equals(menu)) {
            // usage 页 Key 选择器：usage 系列、父权兜底，另允许 keys 入口（可查看 key 的角色）
            return principal.hasAnyPerm(
                    "menu:model:usage", "menu:model", "menu:bill", "menu:user",
                    "menu:user:usage", "menu:user:keys", "menu:model:keys"
            );
        }
        if ("menu:user:usage".equals(menu)) {
            // chat-round：仅对能看到调用流水的管理员开放；不额外放宽到 keys 菜单
            return principal.hasAnyPerm("menu:model:usage", "menu:model", "menu:bill", "menu:user");
        }
        return principal.hasPerm("menu:model");
    }
}
