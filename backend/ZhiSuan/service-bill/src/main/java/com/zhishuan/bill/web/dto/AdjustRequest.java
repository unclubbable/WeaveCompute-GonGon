package com.zhishuan.bill.web.dto;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

public class AdjustRequest {

    @NotNull(message = "userId 不能为空")
    private Long userId;
    @NotNull(message = "金额不能为空")
    private Long amountCents;
    private Boolean permanent;
    private String expireAt;
    @NotBlank(message = "原因必填")
    private String remark;

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getAmountCents() { return amountCents; }
    public void setAmountCents(Long amountCents) { this.amountCents = amountCents; }
    public Boolean getPermanent() { return permanent; }
    public void setPermanent(Boolean permanent) { this.permanent = permanent; }
    public String getExpireAt() { return expireAt; }
    public void setExpireAt(String expireAt) { this.expireAt = expireAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
