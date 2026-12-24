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
 */
@Service
public class AdminRouterService {

    public List<Map<String, Object>> routersFor(AdminPrincipal principal) {
        Set<String> menus = principal.getPermissions().stream()
                .filter(p -> p != null && p.startsWith("menu:"))
                .collect(Collectors.toSet());

        List<Map<String, Object>> roots = new ArrayList<>();

        if (menus.contains("menu:model") || hasAnyModelChild(menus)) {
            boolean parentOnly = menus.contains("menu:model") && !hasAnyModelChild(menus);
            List<Map<String, Object>> children = new ArrayList<>();
            maybeAdd(children, menus, parentOnly, "menu:model:contracts", "ModelContracts", "contracts",
                    "model/ContractView", "厂商合同");
            maybeAdd(children, menus, parentOnly, "menu:model:channels", "ModelChannels", "channels",
                    "model/ChannelView", "渠道与 Key");
            maybeAdd(children, menus, parentOnly, "menu:model:catalog", "ModelCatalog", "catalog",
                    "model/CatalogView", "模型目录");
            maybeAdd(children, menus, parentOnly, "menu:model:usage", "ModelUsage", "usage",
                    "model/UsageView", "流水三栏");
            if (!children.isEmpty()) {
                Map<String, Object> model = new LinkedHashMap<>();
                model.put("name", "Model");
                model.put("path", "/model");
                model.put("component", "Layout");
                model.put("redirect", "/model/" + children.get(0).get("path"));
                Map<String, Object> meta = new LinkedHashMap<>();
                meta.put("title", "模型管理");
                meta.put("perm", "menu:model");
                model.put("meta", meta);
                model.put("children", children);
                roots.add(model);
            }
        }

        return roots;
    }

    private static boolean hasAnyModelChild(Set<String> menus) {
        return menus.contains("menu:model:contracts")
                || menus.contains("menu:model:channels")
                || menus.contains("menu:model:catalog")
                || menus.contains("menu:model:usage");
    }

    private static void maybeAdd(List<Map<String, Object>> children, Set<String> menus, boolean parentOnly,
                                 String perm, String name, String path, String component, String title) {
        if (!menus.contains(perm) && !parentOnly) {
            return;
        }
        Map<String, Object> child = new LinkedHashMap<>();
        child.put("name", name);
        child.put("path", path);
        child.put("component", component);
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("title", title);
        meta.put("perm", perm);
        child.put("meta", meta);
        children.add(child);
    }
}
