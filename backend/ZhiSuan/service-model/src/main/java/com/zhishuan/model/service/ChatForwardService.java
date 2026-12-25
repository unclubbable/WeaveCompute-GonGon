package com.zhishuan.model.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.model.client.BillClient;
import com.zhishuan.model.repo.CatalogRepository;
import com.zhishuan.model.repo.ChannelKeyRepository;
import com.zhishuan.model.repo.ChannelRepository;
import com.zhishuan.model.repo.ContractRepository;
import com.zhishuan.model.security.ApiKeyPrincipal;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ChatForwardService {

    public static final class CompletionResult {
        private final Map<String, Object> openaiResp;
        private final String assistantContent;
        private final int promptTokens;
        private final int completionTokens;
        private final long catalogId;
        private final String modelCode;
        private final Long channelId;
        private final Long contractId;
        private final String requestId;

        public CompletionResult(Map<String, Object> openaiResp,
                                String assistantContent,
                                int promptTokens,
                                int completionTokens,
                                long catalogId,
                                String modelCode,
                                Long channelId,
                                Long contractId,
                                String requestId) {
            this.openaiResp = openaiResp;
            this.assistantContent = assistantContent;
            this.promptTokens = promptTokens;
            this.completionTokens = completionTokens;
            this.catalogId = catalogId;
            this.modelCode = modelCode;
            this.channelId = channelId;
            this.contractId = contractId;
            this.requestId = requestId;
        }

        public Map<String, Object> getOpenaiResp() {
            return openaiResp;
        }

        public String getAssistantContent() {
            return assistantContent;
        }

        public int getPromptTokens() {
            return promptTokens;
        }

        public int getCompletionTokens() {
            return completionTokens;
        }

        public long getCatalogId() {
            return catalogId;
        }

        public String getModelCode() {
            return modelCode;
        }

        public Long getChannelId() {
            return channelId;
        }

        public Long getContractId() {
            return contractId;
        }

        public String getRequestId() {
            return requestId;
        }
    }

    private final CatalogRepository catalogRepository;
    private final ChannelRepository channelRepository;
    private final ChannelKeyRepository channelKeyRepository;
    private final ContractRepository contractRepository;
    private final BillClient billClient;
    private final ObjectMapper objectMapper;
    private final RestTemplate upstreamRestTemplate;

    public ChatForwardService(CatalogRepository catalogRepository,
                              ChannelRepository channelRepository,
                              ChannelKeyRepository channelKeyRepository,
                              ContractRepository contractRepository,
                              BillClient billClient,
                              ObjectMapper objectMapper) {
        this.catalogRepository = catalogRepository;
        this.channelRepository = channelRepository;
        this.channelKeyRepository = channelKeyRepository;
        this.contractRepository = contractRepository;
        this.billClient = billClient;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10_000);
        factory.setReadTimeout(120_000);
        this.upstreamRestTemplate = new RestTemplate(factory);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> chatCompletions(ApiKeyPrincipal principal, Map<String, Object> body) {
        if (body == null || body.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请求体不能为空");
        }
        Object streamFlag = body.get("stream");
        if (Boolean.TRUE.equals(streamFlag) || "true".equalsIgnoreCase(String.valueOf(streamFlag))) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "暂不支持 stream，请设 stream=false");
        }

        String modelCode = asText(body.get("model"));
        if (!StringUtils.hasText(modelCode)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "model 不能为空");
        }

        Object messagesObj = body.get("messages");
        if (!(messagesObj instanceof List) || ((List<?>) messagesObj).isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "messages 不能为空");
        }
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> messages = (List<Map<String, Object>>) messagesObj;

        Double temperature = asDouble(body.get("temperature"));
        Integer maxTokens = asInteger(body.get("max_tokens"));

        CompletionResult result = complete(
                principal.getUserId(),
                principal.getKeyId(),
                modelCode.trim(),
                messages,
                temperature,
                maxTokens,
                "API",
                false
        );
        return result.getOpenaiResp();
    }

    /**
     * 统一补全：校验目录/渠道/合同与余额 → 调上游或 mock → 三栏扣费。
     *
     * @param requireChatEnabled true 时要求目录 chat_enabled=1 且 visible_c=1（C 端问答）
     */
    public CompletionResult complete(long userId,
                                     Long apiKeyId,
                                     String modelCode,
                                     List<Map<String, Object>> messages,
                                     Double temperature,
                                     Integer maxTokens,
                                     String source,
                                     boolean requireChatEnabled) {
        if (!StringUtils.hasText(modelCode)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "model 不能为空");
        }
        if (messages == null || messages.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "messages 不能为空");
        }

        Map<String, Object> catalog = catalogRepository.findByModelCode(modelCode.trim());
        if (catalog == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "模型不存在");
        }
        if (((Number) catalog.get("status")).intValue() != 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "模型未上架");
        }
        if (requireChatEnabled) {
            if (((Number) catalog.get("visibleC")).intValue() != 1) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "模型不对 C 端开放");
            }
            if (((Number) catalog.get("chatEnabled")).intValue() != 1) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "模型未开放网页问答");
            }
        }
        Long channelId = (Long) catalog.get("channelId");
        Long contractId = (Long) catalog.get("contractId");
        if (channelId == null || contractId == null) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "模型未绑定渠道或合同");
        }

        Map<String, Object> channel = channelRepository.findById(channelId);
        if (channel == null || ((Number) channel.get("status")).intValue() != 1) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "上游渠道不可用");
        }
        Map<String, Object> contract = contractRepository.findById(contractId);
        if (contract == null || ((Number) contract.get("status")).intValue() != 1) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "合同未生效");
        }

        long available = billClient.availableCents(userId);
        if (available <= 0) {
            throw new BusinessException(ResultCode.BALANCE_NOT_ENOUGH);
        }

        String protocol = asText(channel.get("protocol"));
        boolean mock = "mock".equalsIgnoreCase(protocol)
                || String.valueOf(channel.get("baseUrl")).toLowerCase().startsWith("mock://");

        Map<String, Object> upstreamBody = new HashMap<>();
        upstreamBody.put("model", modelCode.trim());
        upstreamBody.put("messages", messages);
        upstreamBody.put("stream", false);
        if (temperature != null) {
            upstreamBody.put("temperature", temperature);
        }
        if (maxTokens != null && maxTokens > 0) {
            upstreamBody.put("max_tokens", maxTokens);
        }

        Map<String, Object> openaiResp;
        if (mock) {
            openaiResp = mockCompletion(modelCode.trim(), upstreamBody);
        } else {
            String plainKey = channelKeyRepository.findActivePlainKey(channelId);
            if (!StringUtils.hasText(plainKey)) {
                throw new BusinessException(ResultCode.BUSINESS_ERROR, "渠道无可用上游 Key");
            }
            openaiResp = callUpstream(asText(channel.get("baseUrl")), plainKey, upstreamBody);
        }

        int promptTokens = 0;
        int completionTokens = 0;
        Object usageObj = openaiResp.get("usage");
        if (usageObj instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> usage = (Map<String, Object>) usageObj;
            promptTokens = asInt(usage.get("prompt_tokens"));
            completionTokens = asInt(usage.get("completion_tokens"));
        }
        if (promptTokens < 0 || completionTokens < 0) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "上游用量异常");
        }

        String assistantContent = extractAssistantContent(openaiResp);
        if (!StringUtils.hasText(assistantContent)) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "上游未返回助手内容");
        }

        String requestId = ("CHAT".equalsIgnoreCase(source) ? "chat-" : "fwd-")
                + UUID.randomUUID().toString().replace("-", "");
        long priceIn = ((Number) catalog.get("priceIn")).longValue();
        long priceOut = ((Number) catalog.get("priceOut")).longValue();
        long costIn = ((Number) contract.get("costIn")).longValue();
        long costOut = ((Number) contract.get("costOut")).longValue();
        long catalogId = ((Number) catalog.get("id")).longValue();
        String src = StringUtils.hasText(source) ? source.trim() : "API";

        billClient.chargeUsage(
                userId, apiKeyId, catalogId, modelCode.trim(),
                channelId, contractId,
                promptTokens, completionTokens,
                priceIn, priceOut, costIn, costOut,
                src, requestId
        );

        return new CompletionResult(
                openaiResp, assistantContent, promptTokens, completionTokens,
                catalogId, modelCode.trim(), channelId, contractId, requestId
        );
    }

    @SuppressWarnings("unchecked")
    private static String extractAssistantContent(Map<String, Object> openaiResp) {
        Object choicesObj = openaiResp.get("choices");
        if (!(choicesObj instanceof List) || ((List<?>) choicesObj).isEmpty()) {
            return null;
        }
        Object first = ((List<?>) choicesObj).get(0);
        if (!(first instanceof Map)) {
            return null;
        }
        Object message = ((Map<String, Object>) first).get("message");
        if (!(message instanceof Map)) {
            return null;
        }
        Object content = ((Map<String, Object>) message).get("content");
        return content == null ? null : String.valueOf(content);
    }

    private Map<String, Object> callUpstream(String baseUrl, String apiKey, Map<String, Object> body) {
        if (!StringUtils.hasText(baseUrl)) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "渠道 Base URL 未配置");
        }
        String url = baseUrl.trim().replaceAll("/+$", "") + "/chat/completions";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey.trim());
        try {
            ResponseEntity<String> resp = upstreamRestTemplate.exchange(
                    url, HttpMethod.POST, new HttpEntity<>(body, headers), String.class
            );
            if (!resp.getStatusCode().is2xxSuccessful() || !StringUtils.hasText(resp.getBody())) {
                throw new BusinessException(ResultCode.BUSINESS_ERROR, "上游调用失败");
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> parsed = objectMapper.readValue(resp.getBody(), Map.class);
            return parsed;
        } catch (BusinessException ex) {
            throw ex;
        } catch (RestClientException ex) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "上游不可用");
        } catch (Exception ex) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "上游响应解析失败");
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> mockCompletion(String modelCode, Map<String, Object> body) {
        int promptTokens = Math.max(estimatePromptTokens(body.get("messages")), 10_000);
        int completionTokens = 5_000;
        String content = "织算 mock 响应：模型 " + modelCode + " 已连通（假桩渠道，不访问真实上游）。";

        Map<String, Object> message = new HashMap<>();
        message.put("role", "assistant");
        message.put("content", content);

        Map<String, Object> choice = new HashMap<>();
        choice.put("index", 0);
        choice.put("message", message);
        choice.put("finish_reason", "stop");

        Map<String, Object> usage = new HashMap<>();
        usage.put("prompt_tokens", promptTokens);
        usage.put("completion_tokens", completionTokens);
        usage.put("total_tokens", promptTokens + completionTokens);

        Map<String, Object> out = new HashMap<>();
        out.put("id", "chatcmpl-mock-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        out.put("object", "chat.completion");
        out.put("created", System.currentTimeMillis() / 1000);
        out.put("model", modelCode);
        List<Map<String, Object>> choices = new ArrayList<>();
        choices.add(choice);
        out.put("choices", choices);
        out.put("usage", usage);
        return out;
    }

    @SuppressWarnings("unchecked")
    private static int estimatePromptTokens(Object messagesObj) {
        if (!(messagesObj instanceof List)) {
            return 8;
        }
        int chars = 0;
        for (Object item : (List<?>) messagesObj) {
            if (item instanceof Map) {
                Object content = ((Map<String, Object>) item).get("content");
                if (content != null) {
                    chars += String.valueOf(content).length();
                }
            }
        }
        int tokens = Math.max(8, (chars + 3) / 4);
        return Math.min(tokens, 4096);
    }

    private static String asText(Object v) {
        return v == null ? null : String.valueOf(v).trim();
    }

    private static int asInt(Object v) {
        if (v instanceof Number) {
            return ((Number) v).intValue();
        }
        if (v == null) {
            return 0;
        }
        try {
            return Integer.parseInt(String.valueOf(v));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private static Double asDouble(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof Number) {
            return ((Number) v).doubleValue();
        }
        try {
            return Double.parseDouble(String.valueOf(v).trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Integer asInteger(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof Number) {
            return ((Number) v).intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
