package com.zhishuan.model.web.dto;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

public class ChannelSaveRequest {

    @NotNull(message = "厂商不能为空")
    private Long providerId;
    @NotBlank(message = "渠道名称不能为空")
    private String name;
    @NotBlank(message = "baseUrl 不能为空")
    private String baseUrl;
    private String protocol;
    private Integer priority;
    private String remark;
    private Integer status;

    public Long getProviderId() { return providerId; }
    public void setProviderId(Long providerId) { this.providerId = providerId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
    public String getProtocol() { return protocol; }
    public void setProtocol(String protocol) { this.protocol = protocol; }
    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
}
