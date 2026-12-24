package com.zhishuan.model.security;

import com.zhishuan.common.security.AdminPathPermSupport;
import org.springframework.stereotype.Component;

@Component
public class ModelAdminPathPermSupport implements AdminPathPermSupport {

    @Override
    public String menuOf(String uri) {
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
        return "";
    }

    @Override
    public String parentMenu() {
        return "menu:model";
    }
}
