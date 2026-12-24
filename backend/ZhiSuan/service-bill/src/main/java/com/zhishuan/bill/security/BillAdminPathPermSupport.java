package com.zhishuan.bill.security;

import com.zhishuan.common.security.AdminPathPermSupport;
import com.zhishuan.common.security.AdminPrincipal;
import org.springframework.stereotype.Component;

@Component
public class BillAdminPathPermSupport implements AdminPathPermSupport {

    @Override
    public String menuOf(String uri) {
        if (uri != null && uri.contains("/usage")) {
            return "menu:model:usage";
        }
        return "menu:bill";
    }

    @Override
    public String writeBtnOf(String uri) {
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
        return "menu:model:usage".equals(menu) && principal.hasPerm("menu:model");
    }
}
