package com.zhishuan.model.web.dto;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

public class ContractSaveRequest {

    @NotNull(message = "厂商不能为空")
    private Long providerId;
    @NotBlank(message = "合同标题不能为空")
    private String title;
    @NotBlank(message = "版本号不能为空")
    private String versionNo;
    @NotNull(message = "采购输入价不能为空")
    @Min(value = 0, message = "采购输入价不能为负")
    private Long costIn;
    @NotNull(message = "采购输出价不能为空")
    @Min(value = 0, message = "采购输出价不能为负")
    private Long costOut;
    private Long fileId;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private Integer status;

    public Long getProviderId() { return providerId; }
    public void setProviderId(Long providerId) { this.providerId = providerId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getVersionNo() { return versionNo; }
    public void setVersionNo(String versionNo) { this.versionNo = versionNo; }
    public Long getCostIn() { return costIn; }
    public void setCostIn(Long costIn) { this.costIn = costIn; }
    public Long getCostOut() { return costOut; }
    public void setCostOut(Long costOut) { this.costOut = costOut; }
    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }
    public LocalDateTime getStartAt() { return startAt; }
    public void setStartAt(LocalDateTime startAt) { this.startAt = startAt; }
    public LocalDateTime getEndAt() { return endAt; }
    public void setEndAt(LocalDateTime endAt) { this.endAt = endAt; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
}
