package com.zhishuan.bill.web.dto;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

public class ChargeUsageRequest {

    @NotNull(message = "userId 不能为空")
    private Long userId;
    private Long apiKeyId;
    private Long modelCatalogId;
    @NotBlank(message = "modelCode 不能为空")
    private String modelCode;
    private Long channelId;
    private Long contractId;
    @Min(value = 0, message = "token 不能为负")
    private int promptTokens;
    @Min(value = 0, message = "token 不能为负")
    private int completionTokens;
    @NotNull @Min(0)
    private Long priceIn;
    @NotNull @Min(0)
    private Long priceOut;
    @NotNull @Min(0)
    private Long costIn;
    @NotNull @Min(0)
    private Long costOut;
    private String source;
    @NotBlank(message = "requestId 不能为空")
    private String requestId;

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getApiKeyId() { return apiKeyId; }
    public void setApiKeyId(Long apiKeyId) { this.apiKeyId = apiKeyId; }
    public Long getModelCatalogId() { return modelCatalogId; }
    public void setModelCatalogId(Long modelCatalogId) { this.modelCatalogId = modelCatalogId; }
    public String getModelCode() { return modelCode; }
    public void setModelCode(String modelCode) { this.modelCode = modelCode; }
    public Long getChannelId() { return channelId; }
    public void setChannelId(Long channelId) { this.channelId = channelId; }
    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }
    public int getPromptTokens() { return promptTokens; }
    public void setPromptTokens(int promptTokens) { this.promptTokens = promptTokens; }
    public int getCompletionTokens() { return completionTokens; }
    public void setCompletionTokens(int completionTokens) { this.completionTokens = completionTokens; }
    public Long getPriceIn() { return priceIn; }
    public void setPriceIn(Long priceIn) { this.priceIn = priceIn; }
    public Long getPriceOut() { return priceOut; }
    public void setPriceOut(Long priceOut) { this.priceOut = priceOut; }
    public Long getCostIn() { return costIn; }
    public void setCostIn(Long costIn) { this.costIn = costIn; }
    public Long getCostOut() { return costOut; }
    public void setCostOut(Long costOut) { this.costOut = costOut; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
}
