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

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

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

    /**
     * 调 bill 内部接口取 Key 用量汇总。接口一次最多 1000 个 id，超过时自动分批。
     * 只保留用户可见字段（calls/promptTokens/completionTokens/totalTokens/userAmount/lastUsedAt），
     * bill 响应里未知的字段（成本/费用等）一律丢弃；从未使用的 key 不在返回 map 中。
     */
    public Map<Long, Map<String, Object>> keyUsageSummaries(Collection<Long> apiKeyIds) {
        if (apiKeyIds == null || apiKeyIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> ids = apiKeyIds.stream()
                .filter(id -> id != null && id > 0)
                .distinct()
                .collect(Collectors.toList());
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, Map<String, Object>> out = new LinkedHashMap<>();
        final int batchSize = 1000;
        for (int from = 0; from < ids.size(); from += batchSize) {
            List<Long> chunk = new ArrayList<>(ids.subList(from, Math.min(from + batchSize, ids.size())));
            Map<String, Object> body = new HashMap<>();
            body.put("apiKeyIds", chunk);
            Map<String, Object> data = post("/api/bill/internal/usage/key-summary", body);
            if (data == null) {
                continue;
            }
            Object raw = data.get("summaries");
            if (!(raw instanceof List)) {
                continue;
            }
            for (Object item : (List<?>) raw) {
                if (!(item instanceof Map)) {
                    continue;
                }
                Map<?, ?> summary = (Map<?, ?>) item;
                Long id = asLongOrNull(summary.get("apiKeyId"));
                if (id == null || id <= 0) {
                    continue;
                }
                out.put(id, normalizeKeyUsage(summary));
            }
        }
        return out;
    }

    /** 从未使用的 Key 用零值兜底（不含任何上游成本/费用字段）。 */
    public static Map<String, Object> zeroKeyUsage() {
        Map<String, Object> usage = new LinkedHashMap<>();
        usage.put("calls", 0L);
        usage.put("promptTokens", 0L);
        usage.put("completionTokens", 0L);
        usage.put("totalTokens", 0L);
        usage.put("userAmount", 0L);
        usage.put("lastUsedAt", null);
        return usage;
    }

    private static Map<String, Object> normalizeKeyUsage(Map<?, ?> summary) {
        long calls = asLong(summary.get("calls"));
        long promptTokens = asLong(summary.get("promptTokens"));
        long completionTokens = asLong(summary.get("completionTokens"));
        Long rawTotal = asLongOrNull(summary.get("totalTokens"));
        long totalTokens = rawTotal == null ? promptTokens + completionTokens : rawTotal;
        long userAmount = asLong(summary.get("userAmount"));
        Object rawLastUsedAt = summary.get("lastUsedAt");
        String lastUsedAt = rawLastUsedAt == null ? null : String.valueOf(rawLastUsedAt);
        if (lastUsedAt != null && lastUsedAt.isEmpty()) {
            lastUsedAt = null;
        }
        Map<String, Object> usage = new LinkedHashMap<>();
        usage.put("calls", calls);
        usage.put("promptTokens", promptTokens);
        usage.put("completionTokens", completionTokens);
        usage.put("totalTokens", totalTokens);
        usage.put("userAmount", userAmount);
        usage.put("lastUsedAt", lastUsedAt);
        return usage;
    }

    private static long asLong(Object v) {
        Long parsed = asLongOrNull(v);
        return parsed == null ? 0L : parsed;
    }

    private static Long asLongOrNull(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof Number) {
            return ((Number) v).longValue();
        }
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException ex) {
            return null;
        }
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
