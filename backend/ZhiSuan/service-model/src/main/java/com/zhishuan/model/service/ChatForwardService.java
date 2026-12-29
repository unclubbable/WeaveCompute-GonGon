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
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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
    private final ChatFileService chatFileService;
    private final UpstreamDocumentService upstreamDocumentService;
    private final ObjectMapper objectMapper;
    private final RestTemplate upstreamRestTemplate;
    private final HttpClient upstreamHttpClient;

    public ChatForwardService(CatalogRepository catalogRepository,
                              ChannelRepository channelRepository,
                              ChannelKeyRepository channelKeyRepository,
                              ContractRepository contractRepository,
                              BillClient billClient,
                              ChatFileService chatFileService,
                              UpstreamDocumentService upstreamDocumentService,
                              ObjectMapper objectMapper) {
        this.catalogRepository = catalogRepository;
        this.channelRepository = channelRepository;
        this.channelKeyRepository = channelKeyRepository;
        this.contractRepository = contractRepository;
        this.billClient = billClient;
        this.chatFileService = chatFileService;
        this.upstreamDocumentService = upstreamDocumentService;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10_000);
        // 文档 OCR / reasoning 可能较慢
        factory.setReadTimeout(180_000);
        factory.setProxy(java.net.Proxy.NO_PROXY);
        this.upstreamRestTemplate = new RestTemplate(factory);
        this.upstreamHttpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(15))
                .proxy(HttpClient.Builder.NO_PROXY)
                .build();
    }

    /** 开放 API 非流式：成功返回上游形态 JSON。 */
    @SuppressWarnings("unchecked")
    public Map<String, Object> chatCompletions(ApiKeyPrincipal principal, Map<String, Object> body) {
        OpenApiRequest req = parseOpenApiRequest(body);
        CompletionResult result = complete(
                principal.getUserId(),
                principal.getKeyId(),
                req.modelCode,
                req.messages,
                req.temperature,
                req.maxTokens,
                "API",
                false
        );
        return result.getOpenaiResp();
    }

    /**
     * 开放 API 流式：校验在返回前同步完成（失败仍走 Result）；
     * 成功后以 OpenAI SSE（text/event-stream）透传上游 chunk，结束后三栏扣费。
     */
    @SuppressWarnings("unchecked")
    public StreamingResponseBody chatCompletionsStream(ApiKeyPrincipal principal, Map<String, Object> body) {
        OpenApiRequest req = parseOpenApiRequest(body);
        PreparedCall prepared = prepareCall(
                principal.getUserId(),
                principal.getKeyId(),
                req.modelCode,
                req.messages,
                req.temperature,
                req.maxTokens,
                "API",
                false
        );
        return outputStream -> writeOpenApiStream(outputStream, prepared);
    }

    public static boolean wantsStream(Map<String, Object> body) {
        if (body == null) return false;
        Object streamFlag = body.get("stream");
        return Boolean.TRUE.equals(streamFlag) || "true".equalsIgnoreCase(String.valueOf(streamFlag));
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
        PreparedCall prepared = prepareCall(
                userId, apiKeyId, modelCode, messages, temperature, maxTokens, source, requireChatEnabled);

        Map<String, Object> upstreamBody = buildUpstreamBody(prepared, false);
        Map<String, Object> openaiResp;
        if (prepared.mock) {
            openaiResp = mockCompletion(prepared.modelCode, upstreamBody);
        } else {
            openaiResp = callUpstream(prepared.baseUrl, prepared.plainKey, upstreamBody);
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

        String requestId = chargePrepared(prepared, promptTokens, completionTokens);
        return new CompletionResult(
                openaiResp, assistantContent, promptTokens, completionTokens,
                prepared.catalogId, prepared.modelCode, prepared.channelId, prepared.contractId, requestId
        );
    }

    private static final class OpenApiRequest {
        private final String modelCode;
        private final List<Map<String, Object>> messages;
        private final Double temperature;
        private final Integer maxTokens;

        private OpenApiRequest(String modelCode, List<Map<String, Object>> messages,
                               Double temperature, Integer maxTokens) {
            this.modelCode = modelCode;
            this.messages = messages;
            this.temperature = temperature;
            this.maxTokens = maxTokens;
        }
    }

    private static final class PreparedCall {
        private final long userId;
        private final Long apiKeyId;
        private final String modelCode;
        private final long catalogId;
        private final Long channelId;
        private final Long contractId;
        private final Map<String, Object> catalog;
        private final Map<String, Object> contract;
        private final List<Map<String, Object>> preparedMessages;
        private final Double temperature;
        private final Integer maxTokens;
        private final boolean mock;
        private final String baseUrl;
        private final String plainKey;
        private final String source;

        private PreparedCall(long userId, Long apiKeyId, String modelCode, long catalogId,
                             Long channelId, Long contractId,
                             Map<String, Object> catalog, Map<String, Object> contract,
                             List<Map<String, Object>> preparedMessages,
                             Double temperature, Integer maxTokens,
                             boolean mock, String baseUrl, String plainKey, String source) {
            this.userId = userId;
            this.apiKeyId = apiKeyId;
            this.modelCode = modelCode;
            this.catalogId = catalogId;
            this.channelId = channelId;
            this.contractId = contractId;
            this.catalog = catalog;
            this.contract = contract;
            this.preparedMessages = preparedMessages;
            this.temperature = temperature;
            this.maxTokens = maxTokens;
            this.mock = mock;
            this.baseUrl = baseUrl;
            this.plainKey = plainKey;
            this.source = source;
        }
    }

    @SuppressWarnings("unchecked")
    private OpenApiRequest parseOpenApiRequest(Map<String, Object> body) {
        if (body == null || body.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请求体不能为空");
        }
        String modelCode = asText(body.get("model"));
        if (!StringUtils.hasText(modelCode)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "model 不能为空");
        }
        Object messagesObj = body.get("messages");
        if (!(messagesObj instanceof List) || ((List<?>) messagesObj).isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "messages 不能为空");
        }
        return new OpenApiRequest(
                modelCode.trim(),
                (List<Map<String, Object>>) messagesObj,
                asDouble(body.get("temperature")),
                asInteger(body.get("max_tokens"))
        );
    }

    private PreparedCall prepareCall(long userId,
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

        requireInputModalities(catalog, messages);

        String protocol = asText(channel.get("protocol"));
        String baseUrl = asText(channel.get("baseUrl"));
        boolean mock = "mock".equalsIgnoreCase(protocol)
                || (baseUrl != null && baseUrl.toLowerCase(Locale.ROOT).startsWith("mock://"));

        String plainKey = null;
        if (!mock) {
            plainKey = channelKeyRepository.findActivePlainKey(channelId);
            if (!StringUtils.hasText(plainKey)) {
                throw new BusinessException(ResultCode.BUSINESS_ERROR, "渠道无可用上游 Key");
            }
        }

        List<Map<String, Object>> preparedMessages = prepareMessagesForUpstream(
                messages, userId, baseUrl, plainKey, mock);

        return new PreparedCall(
                userId, apiKeyId, modelCode.trim(),
                ((Number) catalog.get("id")).longValue(),
                channelId, contractId, catalog, contract, preparedMessages,
                temperature, maxTokens, mock, baseUrl, plainKey,
                StringUtils.hasText(source) ? source.trim() : "API"
        );
    }

    private Map<String, Object> buildUpstreamBody(PreparedCall prepared, boolean stream) {
        Map<String, Object> upstreamBody = new HashMap<>();
        upstreamBody.put("model", prepared.modelCode);
        upstreamBody.put("messages", prepared.preparedMessages);
        upstreamBody.put("stream", stream);
        if (stream) {
            Map<String, Object> streamOptions = new HashMap<>();
            streamOptions.put("include_usage", true);
            upstreamBody.put("stream_options", streamOptions);
        }
        if (prepared.temperature != null) {
            upstreamBody.put("temperature", prepared.temperature);
        }
        if (prepared.maxTokens != null && prepared.maxTokens > 0) {
            upstreamBody.put("max_tokens", prepared.maxTokens);
        }
        return upstreamBody;
    }

    private String chargePrepared(PreparedCall prepared, int promptTokens, int completionTokens) {
        String requestId = ("CHAT".equalsIgnoreCase(prepared.source) ? "chat-" : "fwd-")
                + UUID.randomUUID().toString().replace("-", "");
        long priceIn = ((Number) prepared.catalog.get("priceIn")).longValue();
        long priceOut = ((Number) prepared.catalog.get("priceOut")).longValue();
        long costIn = ((Number) prepared.contract.get("costIn")).longValue();
        long costOut = ((Number) prepared.contract.get("costOut")).longValue();
        billClient.chargeUsage(
                prepared.userId, prepared.apiKeyId, prepared.catalogId, prepared.modelCode,
                prepared.channelId, prepared.contractId,
                promptTokens, completionTokens,
                priceIn, priceOut, costIn, costOut,
                prepared.source, requestId
        );
        return requestId;
    }

    private void writeOpenApiStream(OutputStream outputStream, PreparedCall prepared) throws IOException {
        Writer writer = new OutputStreamWriter(outputStream, StandardCharsets.UTF_8);
        StringBuilder assistantText = new StringBuilder();
        int promptTokens = 0;
        int completionTokens = 0;
        boolean charged = false;
        try {
            if (prepared.mock) {
                StreamUsage usage = writeMockSse(writer, prepared, assistantText);
                promptTokens = usage.promptTokens;
                completionTokens = usage.completionTokens;
            } else {
                StreamUsage usage = proxyUpstreamSse(writer, prepared, assistantText);
                promptTokens = usage.promptTokens;
                completionTokens = usage.completionTokens;
            }
            if (promptTokens <= 0) {
                promptTokens = Math.max(estimatePromptTokens(prepared.preparedMessages), 1);
            }
            if (completionTokens <= 0 && assistantText.length() > 0) {
                completionTokens = Math.max(1, (assistantText.length() + 3) / 4);
            }
            if (assistantText.length() > 0 || promptTokens > 0) {
                chargePrepared(prepared, promptTokens, Math.max(completionTokens, 0));
                charged = true;
            }
            writer.write("data: [DONE]\n\n");
            writer.flush();
        } catch (BusinessException ex) {
            writeSseError(writer, ex.getMessage());
        } catch (IOException ex) {
            if (!charged && assistantText.length() > 0) {
                try {
                    int pt = promptTokens > 0 ? promptTokens : Math.max(estimatePromptTokens(prepared.preparedMessages), 1);
                    int ct = completionTokens > 0 ? completionTokens : Math.max(1, (assistantText.length() + 3) / 4);
                    chargePrepared(prepared, pt, ct);
                } catch (Exception ignore) {
                    // 客户端断开后补扣失败不再向外抛
                }
            }
            throw ex;
        }
    }

    private StreamUsage writeMockSse(Writer writer, PreparedCall prepared, StringBuilder assistantText)
            throws IOException {
        Map<String, Object> full = mockCompletion(prepared.modelCode, buildUpstreamBody(prepared, false));
        String content = extractAssistantContent(full);
        if (!StringUtils.hasText(content)) {
            content = "";
        }
        assistantText.append(content);
        String id = String.valueOf(full.get("id"));
        long created = System.currentTimeMillis() / 1000;
        int step = Math.max(1, content.length() / 6);
        boolean first = true;
        for (int i = 0; i < content.length(); i += step) {
            String piece = content.substring(i, Math.min(content.length(), i + step));
            Map<String, Object> delta = new HashMap<>();
            if (first) {
                delta.put("role", "assistant");
                first = false;
            }
            delta.put("content", piece);
            writeSseData(writer, chunkJson(id, created, prepared.modelCode, delta, null));
        }
        writeSseData(writer, chunkJson(id, created, prepared.modelCode, new HashMap<>(), "stop"));
        int promptTokens = asInt(((Map<?, ?>) full.get("usage")).get("prompt_tokens"));
        int completionTokens = asInt(((Map<?, ?>) full.get("usage")).get("completion_tokens"));
        Map<String, Object> usageChunk = new HashMap<>();
        usageChunk.put("id", id);
        usageChunk.put("object", "chat.completion.chunk");
        usageChunk.put("created", created);
        usageChunk.put("model", prepared.modelCode);
        usageChunk.put("choices", new ArrayList<>());
        usageChunk.put("usage", full.get("usage"));
        writeSseData(writer, usageChunk);
        return new StreamUsage(promptTokens, completionTokens);
    }

    private StreamUsage proxyUpstreamSse(Writer writer, PreparedCall prepared, StringBuilder assistantText)
            throws IOException {
        if (!StringUtils.hasText(prepared.baseUrl)) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "渠道 Base URL 未配置");
        }
        String url = prepared.baseUrl.trim().replaceAll("/+$", "") + "/chat/completions";
        byte[] payload;
        try {
            payload = objectMapper.writeValueAsBytes(buildUpstreamBody(prepared, true));
        } catch (Exception ex) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "组装上游请求失败");
        }
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(300))
                .header("Authorization", "Bearer " + prepared.plainKey.trim())
                .header("Content-Type", "application/json")
                .header("Accept", "text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofByteArray(payload))
                .build();

        HttpResponse<InputStream> resp;
        try {
            resp = upstreamHttpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "上游流式调用被中断");
        } catch (IOException ex) {
            String detail = ex.getMessage();
            if (StringUtils.hasText(detail) && detail.length() > 160) {
                detail = detail.substring(0, 160) + "…";
            }
            throw new BusinessException(ResultCode.BUSINESS_ERROR,
                    StringUtils.hasText(detail) ? ("上游不可用：" + detail) : "上游不可用");
        }
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            String errBody;
            try (InputStream in = resp.body()) {
                errBody = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
            throw new BusinessException(ResultCode.BUSINESS_ERROR, upstreamStreamErrorMessage(resp.statusCode(), errBody));
        }

        int promptTokens = 0;
        int completionTokens = 0;
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(resp.body(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty()) {
                    continue;
                }
                if (!line.startsWith("data:")) {
                    continue;
                }
                String data = line.substring(5).trim();
                if ("[DONE]".equals(data)) {
                    break;
                }
                writer.write("data: ");
                writer.write(data);
                writer.write("\n\n");
                writer.flush();
                try {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> chunk = objectMapper.readValue(data, Map.class);
                    appendDeltaContent(assistantText, chunk);
                    Object usageObj = chunk.get("usage");
                    if (usageObj instanceof Map) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> usage = (Map<String, Object>) usageObj;
                        int pt = asInt(usage.get("prompt_tokens"));
                        int ct = asInt(usage.get("completion_tokens"));
                        if (pt > 0) promptTokens = pt;
                        if (ct > 0) completionTokens = ct;
                    }
                } catch (Exception ignore) {
                    // 非 JSON chunk 原样透传即可
                }
            }
        }
        return new StreamUsage(promptTokens, completionTokens);
    }

    @SuppressWarnings("unchecked")
    private static void appendDeltaContent(StringBuilder assistantText, Map<String, Object> chunk) {
        Object choicesObj = chunk.get("choices");
        if (!(choicesObj instanceof List) || ((List<?>) choicesObj).isEmpty()) {
            return;
        }
        Object first = ((List<?>) choicesObj).get(0);
        if (!(first instanceof Map)) {
            return;
        }
        Object deltaObj = ((Map<String, Object>) first).get("delta");
        if (!(deltaObj instanceof Map)) {
            return;
        }
        Map<String, Object> delta = (Map<String, Object>) deltaObj;
        Object content = delta.get("content");
        if (content != null && StringUtils.hasText(String.valueOf(content))) {
            assistantText.append(content);
            return;
        }
        Object reasoning = delta.get("reasoning_content");
        if (reasoning != null && StringUtils.hasText(String.valueOf(reasoning))) {
            assistantText.append(reasoning);
        }
    }

    private Map<String, Object> chunkJson(String id, long created, String model,
                                          Map<String, Object> delta, String finishReason) {
        Map<String, Object> choice = new HashMap<>();
        choice.put("index", 0);
        choice.put("delta", delta);
        choice.put("finish_reason", finishReason);
        List<Map<String, Object>> choices = new ArrayList<>();
        choices.add(choice);
        Map<String, Object> chunk = new HashMap<>();
        chunk.put("id", id);
        chunk.put("object", "chat.completion.chunk");
        chunk.put("created", created);
        chunk.put("model", model);
        chunk.put("choices", choices);
        return chunk;
    }

    private void writeSseData(Writer writer, Object payload) throws IOException {
        writer.write("data: ");
        writer.write(objectMapper.writeValueAsString(payload));
        writer.write("\n\n");
        writer.flush();
    }

    private void writeSseError(Writer writer, String message) {
        try {
            Map<String, Object> err = new HashMap<>();
            err.put("message", message == null ? "上游流式失败" : message);
            err.put("type", "upstream_error");
            Map<String, Object> wrap = new HashMap<>();
            wrap.put("error", err);
            writeSseData(writer, wrap);
            writer.write("data: [DONE]\n\n");
            writer.flush();
        } catch (IOException ignore) {
            // ignore
        }
    }

    private String upstreamStreamErrorMessage(int status, String body) {
        if (StringUtils.hasText(body)) {
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> parsed = objectMapper.readValue(body, Map.class);
                Object err = parsed.get("error");
                if (err instanceof Map) {
                    Object msg = ((Map<?, ?>) err).get("message");
                    if (msg != null && StringUtils.hasText(String.valueOf(msg))) {
                        String m = String.valueOf(msg).trim();
                        if (m.length() > 200) m = m.substring(0, 200) + "…";
                        return "上游流式失败：" + m;
                    }
                }
            } catch (Exception ignore) {
                // fall through
            }
        }
        return "上游流式失败（HTTP " + status + "）";
    }

    private static final class StreamUsage {
        private final int promptTokens;
        private final int completionTokens;

        private StreamUsage(int promptTokens, int completionTokens) {
            this.promptTokens = promptTokens;
            this.completionTokens = completionTokens;
        }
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
        if (content != null && StringUtils.hasText(String.valueOf(content))) {
            return String.valueOf(content);
        }
        // DeepSeek 部分模型会把短思考写在 reasoning_content，content 为空
        Object reasoning = ((Map<String, Object>) message).get("reasoning_content");
        if (reasoning != null && StringUtils.hasText(String.valueOf(reasoning))) {
            return String.valueOf(reasoning);
        }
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
            String detail = ex.getMessage();
            if (StringUtils.hasText(detail) && detail.length() > 180) {
                detail = detail.substring(0, 180) + "…";
            }
            throw new BusinessException(ResultCode.BUSINESS_ERROR,
                    StringUtils.hasText(detail) ? ("上游不可用：" + detail) : "上游不可用");
        } catch (Exception ex) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "上游响应解析失败");
        }
    }

    /** 按目录 inputModalities 拦截图片/文件 parts。 */
    @SuppressWarnings("unchecked")
    private static void requireInputModalities(Map<String, Object> catalog, List<Map<String, Object>> messages) {
        Set<String> mods = parseModalities(catalog.get("inputModalities"));
        boolean needImage = false;
        boolean needFile = false;
        for (Map<String, Object> msg : messages) {
            Object content = msg.get("content");
            if (!(content instanceof List)) continue;
            for (Object item : (List<?>) content) {
                if (!(item instanceof Map)) continue;
                Map<String, Object> part = (Map<String, Object>) item;
                String type = asText(part.get("type"));
                if ("image_url".equalsIgnoreCase(type)) {
                    needImage = true;
                    continue;
                }
                if (!"file".equalsIgnoreCase(type)) continue;
                String filename = null;
                String contentType = null;
                String dataUrl = null;
                Object fileObj = part.get("file");
                if (fileObj instanceof Map) {
                    Map<String, Object> file = (Map<String, Object>) fileObj;
                    filename = asText(file.get("filename"));
                    dataUrl = asText(file.get("file_data"));
                }
                if (dataUrl == null) {
                    dataUrl = asText(part.get("file_data"));
                }
                if (dataUrl != null && dataUrl.startsWith("data:")) {
                    contentType = mimeFromDataUrl(dataUrl);
                }
                if (UpstreamDocumentService.isImageContentType(contentType)
                        || (filename != null && filename.matches("(?i).+\\.(png|jpe?g|gif|webp)$"))) {
                    needImage = true;
                } else {
                    needFile = true;
                }
            }
        }
        if (needImage && !mods.contains("IMAGE")) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "当前模型不支持图片输入，请更换模型或移除图片");
        }
        if (needFile && !mods.contains("FILE")) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "当前模型不支持文件输入，请更换模型或移除文件");
        }
    }

    /**
     * 文档双推送：把内联 file_data / 平台 file id 先上传上游 Files，再改成 file_id 引用。
     * 图片保持 image_url；已是上游 file-api- id 的直接规范化。
     */
    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> prepareMessagesForUpstream(List<Map<String, Object>> messages,
                                                                  long userId,
                                                                  String baseUrl,
                                                                  String apiKey,
                                                                  boolean mock) {
        List<Map<String, Object>> out = new ArrayList<>(messages.size());
        for (Map<String, Object> msg : messages) {
            Object content = msg.get("content");
            if (!(content instanceof List)) {
                out.add(msg);
                continue;
            }
            List<Object> parts = (List<Object>) content;
            List<Object> newParts = new ArrayList<>(parts.size());
            boolean changed = false;
            for (Object item : parts) {
                if (!(item instanceof Map)) {
                    newParts.add(item);
                    continue;
                }
                Map<String, Object> part = (Map<String, Object>) item;
                String type = asText(part.get("type"));
                if (!"file".equalsIgnoreCase(type)) {
                    newParts.add(part);
                    continue;
                }
                Map<String, Object> rewritten = rewriteFilePart(part, userId, baseUrl, apiKey, mock);
                newParts.add(rewritten);
                if (rewritten != part) {
                    changed = true;
                }
            }
            if (!changed) {
                out.add(msg);
            } else {
                Map<String, Object> copy = new HashMap<>(msg);
                copy.put("content", newParts);
                out.add(copy);
            }
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> rewriteFilePart(Map<String, Object> part,
                                                long userId,
                                                String baseUrl,
                                                String apiKey,
                                                boolean mock) {
        String topFileId = asText(part.get("file_id"));
        Map<String, Object> fileObj = null;
        Object rawFile = part.get("file");
        if (rawFile instanceof Map) {
            fileObj = (Map<String, Object>) rawFile;
        }
        String nestedFileId = fileObj == null ? null : asText(fileObj.get("file_id"));
        String upstreamId = firstNonBlank(topFileId, nestedFileId);
        if (UpstreamDocumentService.isUpstreamFileId(upstreamId)) {
            Map<String, Object> out = new HashMap<>();
            out.put("type", "file");
            out.put("file_id", upstreamId);
            return out;
        }

        String filename = fileObj == null ? null : asText(fileObj.get("filename"));
        String dataUrl = fileObj == null ? null : asText(fileObj.get("file_data"));
        if (dataUrl == null) {
            dataUrl = asText(part.get("file_data"));
        }

        byte[] bytes = null;
        String contentType = null;
        if (UpstreamDocumentService.looksLikePlatformFileId(upstreamId)) {
            Map<String, Object> payload = chatFileService.loadOwnedPayload(userId, Long.parseLong(upstreamId.trim()));
            bytes = (byte[]) payload.get("bytes");
            filename = asText(payload.get("fileName"));
            contentType = asText(payload.get("contentType"));
        } else if (StringUtils.hasText(dataUrl) && dataUrl.startsWith("data:")) {
            contentType = mimeFromDataUrl(dataUrl);
            bytes = decodeDataUrl(dataUrl);
            if (!StringUtils.hasText(filename)) {
                filename = UpstreamDocumentService.isImageContentType(contentType) ? "image.bin" : "file.bin";
            }
        } else {
            throw new BusinessException(ResultCode.PARAM_ERROR,
                    "file 部分需要 file_id（平台附件 id 或上游 file-api-）或 file.file_data");
        }

        // 图片：改走 image_url，避免误走文档 Files API
        if (UpstreamDocumentService.isImageContentType(contentType)
                || (filename != null && filename.matches("(?i).+\\.(png|jpe?g|gif|webp)$"))) {
            String url = dataUrl;
            if (!StringUtils.hasText(url) || !url.startsWith("data:")) {
                String mime = StringUtils.hasText(contentType) ? contentType : "image/png";
                url = "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(bytes);
            }
            Map<String, Object> imageUrl = new HashMap<>();
            imageUrl.put("url", url);
            Map<String, Object> out = new HashMap<>();
            out.put("type", "image_url");
            out.put("image_url", imageUrl);
            return out;
        }

        if (mock) {
            // 假桩不访问上游 Files，保留简要 file 信息
            Map<String, Object> file = new HashMap<>();
            file.put("filename", filename);
            file.put("file_data", "data:" + (contentType == null ? "application/octet-stream" : contentType)
                    + ";base64," + Base64.getEncoder().encodeToString(bytes));
            Map<String, Object> out = new HashMap<>();
            out.put("type", "file");
            out.put("file", file);
            return out;
        }

        String uploadedId = upstreamDocumentService.upload(baseUrl, apiKey, filename, contentType, bytes);
        Map<String, Object> out = new HashMap<>();
        out.put("type", "file");
        out.put("file_id", uploadedId);
        return out;
    }

    private static Set<String> parseModalities(Object raw) {
        Set<String> mods = new HashSet<>();
        if (raw == null) return mods;
        for (String part : String.valueOf(raw).split(",")) {
            String m = part.trim().toUpperCase(Locale.ROOT);
            if (!m.isEmpty()) mods.add(m);
        }
        return mods;
    }

    private static String mimeFromDataUrl(String dataUrl) {
        int colon = dataUrl.indexOf(':');
        int semi = dataUrl.indexOf(';');
        if (colon < 0 || semi < colon) return "application/octet-stream";
        String mime = dataUrl.substring(colon + 1, semi).trim();
        return StringUtils.hasText(mime) ? mime : "application/octet-stream";
    }

    private static byte[] decodeDataUrl(String dataUrl) {
        int comma = dataUrl.indexOf(',');
        if (comma < 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "file_data 不是合法 data URL");
        }
        try {
            return Base64.getDecoder().decode(dataUrl.substring(comma + 1).trim());
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "file_data Base64 无效");
        }
    }

    private static String firstNonBlank(String a, String b) {
        if (StringUtils.hasText(a)) return a.trim();
        if (StringUtils.hasText(b)) return b.trim();
        return null;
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
