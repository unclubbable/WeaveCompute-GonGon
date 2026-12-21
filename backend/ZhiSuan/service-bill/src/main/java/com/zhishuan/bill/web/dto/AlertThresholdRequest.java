package com.zhishuan.bill.web.dto;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;

public class AlertThresholdRequest {

    /** 用户自设阈值（分）。传 null 表示恢复平台默认（仅在 reset 接口用）。 */
    @NotNull(message = "thresholdCents 不能为空")
    @Min(value = 1, message = "阈值至少 1 分")
    private Long thresholdCents;

    public Long getThresholdCents() { return thresholdCents; }
    public void setThresholdCents(Long thresholdCents) { this.thresholdCents = thresholdCents; }
}
