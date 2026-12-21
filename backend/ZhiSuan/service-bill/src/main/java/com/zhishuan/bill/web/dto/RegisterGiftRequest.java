package com.zhishuan.bill.web.dto;

import javax.validation.constraints.NotNull;

public class RegisterGiftRequest {

    @NotNull(message = "userId 不能为空")
    private Long userId;

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
}
