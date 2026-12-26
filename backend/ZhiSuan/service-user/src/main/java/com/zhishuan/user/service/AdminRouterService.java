package com.zhishuan.user.service;

import com.zhishuan.common.security.AdminPrincipal;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 若依风格：按用户 MENU 权限码拼动态路由树（路径/组件在服务端登记，权限在库）。
 * 仅管理端；用户官网不走本树。
 *
 * 信息架构：用户（用户 + 用户 Key + 调用流水）/ 财务 / 模型 / 系统管理（员工 + 角色）。
 */
@Service
public class AdminRouterService {

    public List<Map<String, Object>> routersFor(AdminPrincipal principal) {
        Set<String> menus = principal.getPermissions().stream()
                .filter(p -> p != null && p.startsWith("menu:"))
                .collect(Collectors.toSet());

        List<Map<String, Object>> roots = new ArrayList<>();

        // —— 用户：用户（含管理端账号）/ 用户统一 Key / 调用流水 ——
        List<Map<String, Object>> userChildren = new ArrayList<>();
        boolean userParentOnly = menus.contains("menu:user") && !hasAnyUserChild(menus);
        // 旧 menu:model 父权（只有父权、没有模型子权限）过去会默认展开模型下全部子菜单（含调用流水）。
        // 流水迁到用户下后，这类账号仍应能看到 /user/usage，避免旧权限账号丢失入口。
        boolean modelParentOnly = menus.contains("menu:model") && !hasAnyModelChild(menus);
        if (menus.contains("menu:user:clients") || menus.contains("menu:user:users") || userParentOnly) {
            maybeAdd(userChildren, true, "menu:user:clients", "UserClients", "clients",
                    "user/UserView", "用户", "client");
        }
        // 新码 menu:user:keys；兼容旧 menu:model:keys
        if (menus.contains("menu:user:keys") || menus.contains("menu:model:keys") || userParentOnly) {
            maybeAdd(userChildren, true, "menu:user:keys", "UserKeys", "keys",
                    "user/UserKeyView", "用户 Key", null);
        }
        // 新码 menu:user:usage；兼容旧 menu:model:usage，以及仅父权的 menu:user / menu:model
        if (menus.contains("menu:user:usage") || menus.contains("menu:model:usage")
                || userParentOnly || modelParentOnly) {
            maybeAdd(userChildren, true, "menu:user:usage", "UserUsage", "usage",
                    "user/UsageView", "调用流水", null);
        }
        if (!userChildren.isEmpty()) {
            roots.add(root("User", "/user", "用户", "menu:user", userChildren));
        }

        // —— 财务：财务分析排第一（根 redirect 默认 /bill/finance） ——
        List<Map<String, Object>> billChildren = new ArrayList<>();
        boolean billParentOnly = menus.contains("menu:bill") && !hasAnyBillChild(menus);
        maybeAdd(billChildren, menus, billParentOnly, "menu:bill:finance", "BillFinance", "finance",
                "bill/FinanceView", "财务分析", null);
        maybeAdd(billChildren, menus, billParentOnly, "menu:bill:ledger", "BillLedger", "ledger",
                "bill/LedgerView", "账户流水", null);
        maybeAdd(billChildren, menus, billParentOnly, "menu:bill:alerts", "BillAlerts", "alerts",
                "bill/AlertView", "余额预警", null);
        if (!billChildren.isEmpty()) {
            roots.add(root("Bill", "/bill", "财务与账本", "menu:bill", billChildren));
        }

        // —— 模型：只保留合同 / 渠道 / 目录；调用流水已迁到用户下 ——
        List<Map<String, Object>> modelChildren = new ArrayList<>();
        maybeAdd(modelChildren, menus, modelParentOnly, "menu:model:contracts", "ModelContracts", "contracts",
                "model/ContractView", "厂商合同", null);
        maybeAdd(modelChildren, menus, modelParentOnly, "menu:model:channels", "ModelChannels", "channels",
                "model/ChannelView", "渠道与 Key", null);
        maybeAdd(modelChildren, menus, modelParentOnly, "menu:model:catalog", "ModelCatalog", "catalog",
                "model/CatalogView", "模型目录", null);
        if (!modelChildren.isEmpty()) {
            roots.add(root("Model", "/model", "模型管理", "menu:model", modelChildren));
        }

        // —— 系统管理：管理端员工 + 角色（旧 menu:user:admins / menu:user:roles 兼容） ——
        List<Map<String, Object>> systemChildren = new ArrayList<>();
        boolean systemParentOnly = menus.contains("menu:system") && !hasAnySystemChild(menus);
        if (menus.contains("menu:system:admins") || menus.contains("menu:user:admins") || systemParentOnly) {
            maybeAdd(systemChildren, true, "menu:system:admins", "SystemAdmins", "admins",
                    "user/UserView", "管理端用户", "admin");
        }
        if (menus.contains("menu:system:roles") || menus.contains("menu:user:roles") || systemParentOnly) {
            maybeAdd(systemChildren, true, "menu:system:roles", "SystemRoles", "roles",
                    "user/RoleView", "角色列表", null);
        }
        if (!systemChildren.isEmpty()) {
            roots.add(root("System", "/system", "系统管理", "menu:system", systemChildren));
        }

        return roots;
    }

    private static Map<String, Object> root(String name, String path, String title, String perm,
                                            List<Map<String, Object>> children) {
        Map<String, Object> node = new LinkedHashMap<>();
        node.put("name", name);
        node.put("path", path);
        node.put("component", "Layout");
        node.put("redirect", path + "/" + children.get(0).get("path"));
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("title", title);
        meta.put("perm", perm);
        node.put("meta", meta);
        node.put("children", children);
        return node;
    }

    private static boolean hasAnyUserChild(Set<String> menus) {
        return menus.contains("menu:user:users")
                || menus.contains("menu:user:clients")
                || menus.contains("menu:user:keys")
                || menus.contains("menu:user:usage")
                || menus.contains("menu:model:keys")
                || menus.contains("menu:model:usage");
    }

    private static boolean hasAnySystemChild(Set<String> menus) {
        return menus.contains("menu:system:admins")
                || menus.contains("menu:system:roles")
                || menus.contains("menu:user:admins")
                || menus.contains("menu:user:roles");
    }

    private static boolean hasAnyBillChild(Set<String> menus) {
        return menus.contains("menu:bill:finance")
                || menus.contains("menu:bill:ledger")
                || menus.contains("menu:bill:alerts");
    }

    private static boolean hasAnyModelChild(Set<String> menus) {
        return menus.contains("menu:model:contracts")
                || menus.contains("menu:model:channels")
                || menus.contains("menu:model:catalog")
                // 旧 menu:model:usage 仍算模型子权限：避免仅带旧 usage 码的账号被当成“仅父权”而多拿模型菜单
                || menus.contains("menu:model:usage");
    }

    private static void maybeAdd(List<Map<String, Object>> children, Set<String> menus, boolean parentOnly,
                                 String perm, String name, String path, String component, String title,
                                 String userKind) {
        if (!menus.contains(perm) && !parentOnly) {
            return;
        }
        maybeAdd(children, true, perm, name, path, component, title, userKind);
    }

    private static void maybeAdd(List<Map<String, Object>> children, boolean include,
                                 String perm, String name, String path, String component, String title,
                                 String userKind) {
        if (!include) {
            return;
        }
        Map<String, Object> child = new LinkedHashMap<>();
        child.put("name", name);
        child.put("path", path);
        child.put("component", component);
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("title", title);
        meta.put("perm", perm);
        if (userKind != null) {
            meta.put("userKind", userKind);
        }
        child.put("meta", meta);
        children.add(child);
    }
}
