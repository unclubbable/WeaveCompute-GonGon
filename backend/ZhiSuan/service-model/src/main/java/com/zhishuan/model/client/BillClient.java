package com.zhishuan.model.client;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.Result;
import com.zhishuan.common.result.ResultCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

@Component
public class BillClient {

    private final RestTemplate restTemplate = new RestTemplate();
    private final String baseUrl;
    private final String internalToken;

    public BillClient(@Value("${zhishuan.bill.base-url:http://127.0.0.1:8083}") String baseUrl,
                      @Value("${zhishuan.bill.internal-token:CHANGE_ME}") String internalToken) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.internalToken = internalToken;
    }

    public long availableCents(long userId) {
        Result<Map<String, Object>> result = exchange(
                HttpMethod.GET,
                "/api/bill/internal/wallet/" + userId + "/available",
                null,
                new ParameterizedTypeReference<Result<Map<String, Object>>>() {}
        );
        Object v = result.getData() == null ? null : result.getData().get("availableCents");
        if (v instanceof Number) {
            return ((Number) v).longValue();
        }
        return 0L;
    }

    public Map<String, Object> chargeUsage(long userId, Long apiKeyId, Long modelCatalogId, String modelCode,
                                           Long channelId, Long contractId,
                                           int promptTokens, int completionTokens,
                                           long priceIn, long priceOut, long costIn, long costOut,
                                           String source, String requestId) {
        Map<String, Object> body = new HashMap<>();
        body.put("userId", userId);
        body.put("apiKeyId", apiKeyId);
        body.put("modelCatalogId", modelCatalogId);
        body.put("modelCode", modelCode);
        body.put("channelId", channelId);
        body.put("contractId", contractId);
        body.put("promptTokens", promptTokens);
        body.put("completionTokens", completionTokens);
        body.put("priceIn", priceIn);
        body.put("priceOut", priceOut);
        body.put("costIn", costIn);
        body.put("costOut", costOut);
        body.put("source", source);
        body.put("requestId", requestId);
        return post("/api/bill/internal/usage/charge", body);
    }

    private Map<String, Object> post(String path, Object body) {
        Result<Map<String, Object>> result = exchange(
                HttpMethod.POST,
                path,
                body,
                new ParameterizedTypeReference<Result<Map<String, Object>>>() {}
        );
        return result.getData();
    }

    private <T> Result<T> exchange(HttpMethod method, String path, Object body,
                                   ParameterizedTypeReference<Result<T>> type) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-Zhishuan-Internal-Token", internalToken);
        HttpEntity<Object> entity = new HttpEntity<>(body, headers);
        try {
            ResponseEntity<Result<T>> resp = restTemplate.exchange(baseUrl + path, method, entity, type);
            Result<T> result = resp.getBody();
            if (result == null) {
                throw new BusinessException(ResultCode.SYSTEM_ERROR, "账单服务无响应");
            }
            if (!result.isOk()) {
                throw new BusinessException(result.getCode(), result.getMsg());
            }
            return result;
        } catch (BusinessException ex) {
            throw ex;
        } catch (RestClientException ex) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "账单服务不可用");
        }
    }
}
