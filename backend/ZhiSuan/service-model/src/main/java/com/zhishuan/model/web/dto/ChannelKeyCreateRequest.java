package com.zhishuan.model.web.dto;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

public class ChannelKeyCreateRequest {

    @NotNull(message = "渠道不能为空")
    private Long channelId;
    @NotBlank(message = "上游 Key 不能为空")
    private String apiKey;
    private Integer status;

    public Long getChannelId() { return channelId; }
    public void setChannelId(Long channelId) { this.channelId = channelId; }
    public String getApiKey() { return apiKey; }
    public void setApiKey(String apiKey) { this.apiKey = apiKey; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
}
