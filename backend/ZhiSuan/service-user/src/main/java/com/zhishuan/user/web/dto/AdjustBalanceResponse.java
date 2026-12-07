package com.zhishuan.user.web.dto;

public class AdjustBalanceResponse {

    private Long userId;
    private Long changeCents;
    private Long availableCents;
    private Long batchId;

    public AdjustBalanceResponse() {
    }

    public AdjustBalanceResponse(Long userId, Long changeCents, Long availableCents, Long batchId) {
        this.userId = userId;
        this.changeCents = changeCents;
        this.availableCents = availableCents;
        this.batchId = batchId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getChangeCents() {
        return changeCents;
    }

    public void setChangeCents(Long changeCents) {
        this.changeCents = changeCents;
    }

    public Long getAvailableCents() {
        return availableCents;
    }

    public void setAvailableCents(Long availableCents) {
        this.availableCents = availableCents;
    }

    public Long getBatchId() {
        return batchId;
    }

    public void setBatchId(Long batchId) {
        this.batchId = batchId;
    }
}
