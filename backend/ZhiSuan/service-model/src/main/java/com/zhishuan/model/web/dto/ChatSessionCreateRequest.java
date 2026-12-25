package com.zhishuan.model.web.dto;

import javax.validation.constraints.NotNull;

public class ChatSessionCreateRequest {

    @NotNull(message = "模型目录 id 不能为空")
    private Long modelCatalogId;

    /** 可选；空则用默认「新对话」 */
    private String title;

    public Long getModelCatalogId() {
        return modelCatalogId;
    }

    public void setModelCatalogId(Long modelCatalogId) {
        this.modelCatalogId = modelCatalogId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }
}
