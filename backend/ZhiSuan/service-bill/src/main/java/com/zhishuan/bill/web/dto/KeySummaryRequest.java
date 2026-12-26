package com.zhishuan.bill.web.dto;

import java.util.List;

/** 内部 key 用量汇总请求：{ "apiKeyIds": [1,2,3] }（≤1000 个，去重；空数组合法）。 */
public class KeySummaryRequest {

    private List<Long> apiKeyIds;

    public List<Long> getApiKeyIds() {
        return apiKeyIds;
    }

    public void setApiKeyIds(List<Long> apiKeyIds) {
        this.apiKeyIds = apiKeyIds;
    }
}
