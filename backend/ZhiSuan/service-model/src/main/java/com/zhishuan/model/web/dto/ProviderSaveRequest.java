package com.zhishuan.model.web.dto;

import javax.validation.constraints.NotBlank;

public class ProviderSaveRequest {

    @NotBlank(message = "厂商名称不能为空")
    private String name;
    private String shortName;
    private String logoUrl;
    private String contact;
    private String remark;
    private Integer status;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getShortName() { return shortName; }
    public void setShortName(String shortName) { this.shortName = shortName; }
    public String getLogoUrl() { return logoUrl; }
    public void setLogoUrl(String logoUrl) { this.logoUrl = logoUrl; }
    public String getContact() { return contact; }
    public void setContact(String contact) { this.contact = contact; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
}
