package com.zhishuan.user.support;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 控制台重构后的权限码兼容规则。
 *
 * <p>旧权限码仍保留在 zs_permission 表中（兼容旧客户端/旧接口），但字典、角色返回和
 * 新写入统一使用规范码；启动迁移会把现存角色上的旧码补成规范码。</p>
 */
public final class PermissionCodes {

    public static final String MENU_USER = "menu:user";
    public static final String MENU_USER_USAGE = "menu:user:usage";
    public static final String MENU_USER_CLIENTS = "menu:user:clients";
    public static final String MENU_USER_KEYS = "menu:user:keys";
    public static final String BTN_USER_KEY_EDIT = "btn:user:key:edit";
    public static final String MENU_SYSTEM = "menu:system";
    public static final String MENU_SYSTEM_ADMINS = "menu:system:admins";
    public static final String MENU_SYSTEM_ROLES = "menu:system:roles";
    public static final String MENU_BILL = "menu:bill";
    public static final String MENU_BILL_FINANCE = "menu:bill:finance";

    /** 旧权限码 → 单一规范码（用于角色 permCodes 返回与写入归一化）。 */
    private static final Map<String, String> LEGACY_TO_CANONICAL;
    /** 旧权限码 → 需要补授的规范权限（含父菜单），用于启动时现存角色迁移。 */
    private static final Map<String, List<String>> LEGACY_GRANTS;

    static {
        Map<String, String> toCanonical = new LinkedHashMap<>();
        toCanonical.put("menu:model:usage", MENU_USER_USAGE);
        toCanonical.put("menu:model:keys", MENU_USER_KEYS);
        toCanonical.put("btn:model:key:edit", BTN_USER_KEY_EDIT);
        toCanonical.put("menu:user:users", MENU_USER_CLIENTS);
        toCanonical.put("menu:user:admins", MENU_SYSTEM_ADMINS);
        toCanonical.put("menu:user:roles", MENU_SYSTEM_ROLES);
        LEGACY_TO_CANONICAL = Collections.unmodifiableMap(toCanonical);

        Map<String, List<String>> grants = new LinkedHashMap<>();
        grants.put("menu:model:usage", Collections.unmodifiableList(Arrays.asList(MENU_USER_USAGE, MENU_USER)));
        grants.put("menu:model:keys", Collections.unmodifiableList(Arrays.asList(MENU_USER_KEYS, MENU_USER)));
        grants.put("btn:model:key:edit", Collections.singletonList(BTN_USER_KEY_EDIT));
        grants.put("menu:user:users", Collections.singletonList(MENU_USER_CLIENTS));
        grants.put("menu:user:admins", Collections.unmodifiableList(Arrays.asList(MENU_SYSTEM_ADMINS, MENU_SYSTEM)));
        grants.put("menu:user:roles", Collections.unmodifiableList(Arrays.asList(MENU_SYSTEM_ROLES, MENU_SYSTEM)));
        LEGACY_GRANTS = Collections.unmodifiableMap(grants);
    }

    private PermissionCodes() {
    }

    /** 把旧码映射成规范码；规范码/其它码原样返回。 */
    public static String canonicalOf(String code) {
        if (code == null) {
            return null;
        }
        String mapped = LEGACY_TO_CANONICAL.get(code);
        return mapped == null ? code : mapped;
    }

    public static boolean isLegacy(String code) {
        return code != null && LEGACY_TO_CANONICAL.containsKey(code);
    }

    public static Map<String, String> legacyToCanonical() {
        return LEGACY_TO_CANONICAL;
    }

    public static Map<String, List<String>> legacyGrants() {
        return LEGACY_GRANTS;
    }

    public static List<String> legacyCodes() {
        return new ArrayList<>(LEGACY_TO_CANONICAL.keySet());
    }
}
