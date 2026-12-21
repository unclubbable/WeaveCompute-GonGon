package com.zhishuan.model.web.dto;

import javax.validation.constraints.NotBlank;

public class UserApiKeyUpdateRequest {

    @NotBlank(message = "标题不能为空")
    private String title;
    private String remark;

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
