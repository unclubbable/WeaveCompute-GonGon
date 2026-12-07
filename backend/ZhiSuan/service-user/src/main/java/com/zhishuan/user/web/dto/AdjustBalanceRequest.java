package com.zhishuan.user.web.dto;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

public class AdjustBalanceRequest {

    /** 正数发放，负数扣减；单位：分 */
    @NotNull(message = "金额不能为空")
    private Long amountCents;

    /** 发放时：是否永久；扣减时忽略 */
    @NotNull(message = "请指定是否永久")
    private Boolean permanent;

    /** 非永久发放时必填，格式建议 yyyy-MM-dd'T'HH:mm:ss */
    private String expireAt;

    @NotBlank(message = "原因必填")
    private String remark;

    public Long getAmountCents() {
        return amountCents;
    }

    public void setAmountCents(Long amountCents) {
        this.amountCents = amountCents;
    }

    public Boolean getPermanent() {
        return permanent;
    }

    public void setPermanent(Boolean permanent) {
        this.permanent = permanent;
    }

    public String getExpireAt() {
        return expireAt;
    }

    public void setExpireAt(String expireAt) {
        this.expireAt = expireAt;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }
}
