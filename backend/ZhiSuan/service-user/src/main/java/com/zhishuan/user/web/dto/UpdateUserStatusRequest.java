package com.zhishuan.user.web.dto;

import javax.validation.constraints.NotNull;

public class UpdateUserStatusRequest {

    /** 1 启用 / 0 停用 */
    @NotNull(message = "状态不能为空")
    private Integer status;

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }
}
