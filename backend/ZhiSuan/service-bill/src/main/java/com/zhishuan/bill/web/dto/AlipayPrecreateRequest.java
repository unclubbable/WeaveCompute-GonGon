package com.zhishuan.bill.web.dto;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;

public class AlipayPrecreateRequest {

    @NotNull(message = "金额不能为空")
    @Min(value = 1, message = "金额须为正数（分）")
    private Long amountCents;

    public Long getAmountCents() { return amountCents; }
    public void setAmountCents(Long amountCents) { this.amountCents = amountCents; }
}
