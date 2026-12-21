package com.zhishuan.bill.web.dto;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;

public class RechargeMockRequest {

    @NotNull @Min(1)
    private Long amountCents;
    private Boolean permanent;
    private String expireAt;

    public Long getAmountCents() { return amountCents; }
    public void setAmountCents(Long amountCents) { this.amountCents = amountCents; }
    public Boolean getPermanent() { return permanent; }
    public void setPermanent(Boolean permanent) { this.permanent = permanent; }
    public String getExpireAt() { return expireAt; }
    public void setExpireAt(String expireAt) { this.expireAt = expireAt; }
}
