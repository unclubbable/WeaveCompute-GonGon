package com.zhishuan.user.web.dto;

import java.util.List;

public class SaveRoleRequest {

    /** 新建必填；更新忽略（角色码不可改） */
    private String roleCode;

    private String roleName;

    /** 权限码全量覆盖 */
    private List<String> permCodes;

    public String getRoleCode() {
        return roleCode;
    }

    public void setRoleCode(String roleCode) {
        this.roleCode = roleCode;
    }

    public String getRoleName() {
        return roleName;
    }

    public void setRoleName(String roleName) {
        this.roleName = roleName;
    }

    public List<String> getPermCodes() {
        return permCodes;
    }

    public void setPermCodes(List<String> permCodes) {
        this.permCodes = permCodes;
    }
}
