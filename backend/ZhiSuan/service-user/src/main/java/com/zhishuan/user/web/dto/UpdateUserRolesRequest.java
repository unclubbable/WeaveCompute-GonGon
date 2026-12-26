package com.zhishuan.user.web.dto;

import java.util.List;

public class UpdateUserRolesRequest {

    /** 角色码全量覆盖；空列表表示清空管理角色（变为纯 C/B 用户） */
    private List<String> roleCodes;

    public List<String> getRoleCodes() {
        return roleCodes;
    }

    public void setRoleCodes(List<String> roleCodes) {
        this.roleCodes = roleCodes;
    }
}
