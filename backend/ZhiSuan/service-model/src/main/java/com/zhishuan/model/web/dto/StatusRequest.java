package com.zhishuan.model.web.dto;

import javax.validation.constraints.NotNull;

public class StatusRequest {

    @NotNull(message = "status 不能为空")
    private Integer status;

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
}
