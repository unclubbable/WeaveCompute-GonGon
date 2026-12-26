package com.zhishuan.model.security;

import com.zhishuan.common.security.AdminPrincipal;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModelAdminPathPermSupportTest {

    private final ModelAdminPathPermSupport support = new ModelAdminPathPermSupport();

    @Test
    void menuOfMapsNewAdminReadEndpointsWithoutOverlappingCatalogPaths() {
        assertEquals("menu:user:usage", support.menuOf("/api/model/admin/chat-round"));
        assertEquals("menu:user:key-options", support.menuOf("/api/model/admin/key-options"));
        assertEquals("menu:user:keys", support.menuOf("/api/model/admin/keys"));
        assertEquals("menu:user:keys", support.menuOf("/api/model/admin/keys/query"));
        assertEquals("btn:user:key:edit", support.writeBtnOf("/api/model/admin/keys/3/status"));
        assertEquals("menu:model:catalog", support.menuOf("/api/model/admin/catalog/list"));
    }

    @Test
    void chatRoundAndKeyOptionsFollowUsageCompatibility() {
        for (String perm : Arrays.asList("menu:user:usage", "menu:model:usage", "menu:model", "menu:bill", "menu:user")) {
            AdminPrincipal principal = principal(perm);
            assertTrue(support.allowMenu(principal, "menu:user:usage"), perm);
            assertTrue(support.allowMenu(principal, "menu:user:key-options"), perm);
            if (!"menu:model:usage".equals(perm)) {
                // /admin/keys/query 不单独接受旧 usage 码（规则见契约 §4）
                assertTrue(support.allowMenu(principal, "menu:user:keys"), perm);
            }
        }
    }

    @Test
    void keysOnlyPrincipalCanUseKeyOptionsButNotChatRound() {
        for (String perm : Arrays.asList("menu:user:keys", "menu:model:keys", "menu:user:usage")) {
            AdminPrincipal principal = principal(perm);
            assertTrue(support.allowMenu(principal, "menu:user:keys"), perm);
            assertTrue(support.allowMenu(principal, "menu:user:key-options"), perm);
        }
        assertFalse(support.allowMenu(principal("menu:user:keys"), "menu:user:usage"));
        assertFalse(support.allowMenu(principal("menu:model:keys"), "menu:user:usage"));
    }

    @Test
    void modelCatalogPermissionDoesNotOpenUsageOrKeys() {
        AdminPrincipal catalogOnly = principal("menu:model:catalog");
        assertFalse(support.allowMenu(catalogOnly, "menu:user:usage"));
        assertFalse(support.allowMenu(catalogOnly, "menu:user:key-options"));
        assertFalse(support.allowMenu(catalogOnly, "menu:user:keys"));
        assertTrue(support.allowMenu(catalogOnly, "menu:model:catalog"));
        assertFalse(support.allowMenu(new AdminPrincipal(9L, "x", null, Collections.emptyList(), Collections.emptyList()),
                "menu:user:usage"));
        assertFalse(support.allowMenu(principal("menu:user:clients"), "menu:user:usage"));
    }

    private static AdminPrincipal principal(String... perms) {
        return new AdminPrincipal(2L, "13800000000", "管理员", Collections.singletonList("CUSTOM"),
                Arrays.asList(perms));
    }
}
