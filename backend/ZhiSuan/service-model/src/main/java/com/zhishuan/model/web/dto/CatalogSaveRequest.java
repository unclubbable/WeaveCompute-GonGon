package com.zhishuan.model.web.dto;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

public class CatalogSaveRequest {

    @NotBlank(message = "modelCode 不能为空")
    private String modelCode;
    @NotBlank(message = "展示名称不能为空")
    private String displayName;
    private String brief;
    @NotNull(message = "厂商不能为空")
    private Long providerId;
    private Long contractId;
    private Long channelId;
    @NotNull(message = "售价输入不能为空")
    @Min(value = 0, message = "售价不能为负")
    private Long priceIn;
    @NotNull(message = "售价输出不能为空")
    @Min(value = 0, message = "售价不能为负")
    private Long priceOut;
    @Min(value = 0, message = "官方参考价不能为负")
    private Long officialPriceIn;
    @Min(value = 0, message = "官方参考价不能为负")
    private Long officialPriceOut;
    private String badgeText;
    private Integer ctxLength;
    private String paramNote;
    private String logoUrl;
    private String markLetter;
    private Integer hotPick;
    private Integer visibleC;
    private Integer visibleB;
    private Integer chatEnabled;
    private Integer status;
    private Integer sortNo;

    public String getModelCode() { return modelCode; }
    public void setModelCode(String modelCode) { this.modelCode = modelCode; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getBrief() { return brief; }
    public void setBrief(String brief) { this.brief = brief; }
    public Long getProviderId() { return providerId; }
    public void setProviderId(Long providerId) { this.providerId = providerId; }
    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }
    public Long getChannelId() { return channelId; }
    public void setChannelId(Long channelId) { this.channelId = channelId; }
    public Long getPriceIn() { return priceIn; }
    public void setPriceIn(Long priceIn) { this.priceIn = priceIn; }
    public Long getPriceOut() { return priceOut; }
    public void setPriceOut(Long priceOut) { this.priceOut = priceOut; }
    public Long getOfficialPriceIn() { return officialPriceIn; }
    public void setOfficialPriceIn(Long officialPriceIn) { this.officialPriceIn = officialPriceIn; }
    public Long getOfficialPriceOut() { return officialPriceOut; }
    public void setOfficialPriceOut(Long officialPriceOut) { this.officialPriceOut = officialPriceOut; }
    public String getBadgeText() { return badgeText; }
    public void setBadgeText(String badgeText) { this.badgeText = badgeText; }
    public Integer getCtxLength() { return ctxLength; }
    public void setCtxLength(Integer ctxLength) { this.ctxLength = ctxLength; }
    public String getParamNote() { return paramNote; }
    public void setParamNote(String paramNote) { this.paramNote = paramNote; }
    public String getLogoUrl() { return logoUrl; }
    public void setLogoUrl(String logoUrl) { this.logoUrl = logoUrl; }
    public String getMarkLetter() { return markLetter; }
    public void setMarkLetter(String markLetter) { this.markLetter = markLetter; }
    public Integer getHotPick() { return hotPick; }
    public void setHotPick(Integer hotPick) { this.hotPick = hotPick; }
    public Integer getVisibleC() { return visibleC; }
    public void setVisibleC(Integer visibleC) { this.visibleC = visibleC; }
    public Integer getVisibleB() { return visibleB; }
    public void setVisibleB(Integer visibleB) { this.visibleB = visibleB; }
    public Integer getChatEnabled() { return chatEnabled; }
    public void setChatEnabled(Integer chatEnabled) { this.chatEnabled = chatEnabled; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public Integer getSortNo() { return sortNo; }
    public void setSortNo(Integer sortNo) { this.sortNo = sortNo; }
}
