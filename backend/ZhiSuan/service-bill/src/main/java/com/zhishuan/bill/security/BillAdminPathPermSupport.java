package com.zhishuan.bill.security;

import com.zhishuan.common.security.AdminPathPermSupport;
import com.zhishuan.common.security.AdminPrincipal;
import org.springframework.stereotype.Component;

@Component
public class BillAdminPathPermSupport implements AdminPathPermSupport {

    @Override
    public String menuOf(String uri) {
        if (uri == null) {
            return "menu:bill";
        }
        if (uri.contains("/finance")) {
            return "menu:bill:finance";
        }
        if (uri.contains("/usage")) {
            return "menu:user:usage";
        }
        if (uri.contains("/alerts")) {
            return "menu:bill:alerts";
        }
        if (uri.contains("/ledger") || uri.contains("/grant")) {
            return "menu:bill:ledger";
        }
        return "menu:bill";
    }

    @Override
    public String writeBtnOf(String uri) {
        if (uri != null && uri.contains("/alerts/") && uri.contains("/ack")) {
            return "btn:bill:alert:ack";
        }
        if (uri != null && uri.contains("/grant")) {
            return "btn:user:balance:grant";
        }
        return "";
    }

    @Override
    public String parentMenu() {
        return "menu:bill";
    }

    @Override
    public boolean allowMenu(AdminPrincipal principal, String menu) {
        if (principal.hasPerm(menu) || principal.hasPerm("menu:bill")) {
            return true;
        }
        if ("menu:user:usage".equals(menu)) {
            // 新码 + 旧码 / 旧父权 / 用户父权兼容
            return principal.hasPerm("menu:model:usage")
                    || principal.hasPerm("menu:model")
                    || principal.hasPerm("menu:user");
        }
        if ("menu:model:usage".equals(menu)) {
            return principal.hasPerm("menu:model")
                    || principal.hasPerm("menu:user:usage")
                    || principal.hasPerm("menu:user");
        }
        return false;
    }
}
