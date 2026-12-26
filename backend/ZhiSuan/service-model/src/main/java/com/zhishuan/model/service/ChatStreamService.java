package com.zhishuan.model.service;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.model.client.BillClient;
import com.zhishuan.model.repo.ChatMessageRepository;
import com.zhishuan.model.repo.ChatSessionRepository;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * C 端问答：落库用户消息 → 补全扣费 → 经 WebSocket 推增量 → 落库助手消息。
 */
@Service
public class ChatStreamService {

    private static final int CHUNK_CHARS = 2;
    private static final long CHUNK_SLEEP_MS = 12L;

    private final ChatSessionService chatSessionService;
    private final ChatSessionRepository chatSessionRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ChatForwardService chatForwardService;
    private final BillClient billClient;
    private final ChatFileService chatFileService;
    private final ConcurrentHashMap<String, Boolean> busy = new ConcurrentHashMap<>();

    public ChatStreamService(ChatSessionService chatSessionService,
                             ChatSessionRepository chatSessionRepository,
                             ChatMessageRepository chatMessageRepository,
                             ChatForwardService chatForwardService,
                             BillClient billClient,
                             ChatFileService chatFileService) {
        this.chatSessionService = chatSessionService;
        this.chatSessionRepository = chatSessionRepository;
        this.chatMessageRepository = chatMessageRepository;
        this.chatForwardService = chatForwardService;
        this.billClient = billClient;
        this.chatFileService = chatFileService;
    }

    public void handleChat(WebSocketSession ws,
                           long userId,
                           long sessionId,
                           Long modelCatalogId,
                           String content,
                           List<Long> attachmentIds,
                           Double temperature,
                           Integer maxTokens,
                           com.fasterxml.jackson.databind.ObjectMapper mapper) throws IOException {
        String busyKey = ws.getId();
        if (busy.putIfAbsent(busyKey, Boolean.TRUE) != null) {
            sendJson(ws, mapper, error(ResultCode.BUSINESS_ERROR.getCode(), "上一轮尚未结束"));
            return;
        }
        try {
            String rawText = content == null ? "" : content;
            String text = rawText.trim();
            boolean hasAttachments = attachmentIds != null && !attachmentIds.isEmpty();
            if (!StringUtils.hasText(text) && !hasAttachments) {
                sendJson(ws, mapper, error(ResultCode.PARAM_ERROR.getCode(), "消息内容不能为空"));
                return;
            }
            if (rawText.length() > 32_000) {
                sendJson(ws, mapper, error(ResultCode.PARAM_ERROR.getCode(), "content 过长"));
                return;
            }

            Map<String, Object> session = chatSessionService.requireOwnedSession(userId, sessionId);
            long catalogId = resolveCatalogId(session, modelCatalogId);
            Map<String, Object> catalog = chatSessionService.requireChatableCatalog(catalogId);
            String modelCode = String.valueOf(catalog.get("modelCode"));
            List<Map<String, Object>> files = chatFileService.validateForSend(userId, attachmentIds);
            chatFileService.requireModelSupports(catalog, files);

            List<Map<String, Object>> history = chatMessageRepository.listBySession(sessionId, 200);
            List<Map<String, Object>> messages = new ArrayList<>();
            for (Map<String, Object> row : history) {
                Map<String, Object> m = new HashMap<>();
                m.put("role", row.get("role"));
                String historyContent = row.get("content") == null ? "" : String.valueOf(row.get("content"));
                // Attachment-only user turns are stored with empty text; never forward an
                // empty content string to an upstream. Older attachments are not re-sent.
                if (!StringUtils.hasText(historyContent) && "user".equals(row.get("role"))) {
                    historyContent = "（这条历史消息附带了文件或图片）";
                }
                m.put("content", historyContent);
                messages.add(m);
            }
            Map<String, Object> userMsg = new HashMap<>();
            userMsg.put("role", "user");
            if (files.isEmpty()) {
                userMsg.put("content", text);
            } else {
                userMsg.put("content", chatFileService.contentPartsForModel(files, text));
            }
            messages.add(userMsg);

            long userMessageId = chatMessageRepository.insert(
                    sessionId, catalogId, modelCode, "user", text, null, null
            );
            chatFileService.claimForMessage(userId, files, userMessageId);
            String titleSeed = StringUtils.hasText(text)
                    ? text
                    : (files.isEmpty() ? "新对话" : "附件 · " + String.valueOf(files.get(0).get("fileName")));
            maybeSetTitleFromFirstMessage(session, titleSeed);

            ChatForwardService.CompletionResult result = chatForwardService.complete(
                    userId, null, modelCode, messages, temperature, maxTokens, "CHAT", true
            );

            // 本轮调用已落扣费流水（requestId 由 ChatForwardService 生成），把同一 requestId
            // 关联到本轮用户消息与助手消息，供管理员按 request_id 回看对话。
            String requestId = result.getRequestId();
            chatMessageRepository.updateRequestId(userMessageId, requestId);

            String assistant = result.getAssistantContent();
            pushDeltas(ws, mapper, assistant);

            long assistantMessageId = chatMessageRepository.insert(
                    sessionId, catalogId, modelCode, "assistant", assistant,
                    result.getPromptTokens(), result.getCompletionTokens(), requestId
            );
            chatSessionRepository.updateModel(sessionId, catalogId, modelCode);

            long available = billClient.availableCents(userId);
            Map<String, Object> done = new HashMap<>();
            done.put("type", "done");
            done.put("sessionId", sessionId);
            done.put("userMessageId", userMessageId);
            done.put("assistantMessageId", assistantMessageId);
            done.put("modelCatalogId", catalogId);
            done.put("modelCode", modelCode);
            done.put("requestId", requestId);
            Map<String, Object> usage = new HashMap<>();
            usage.put("promptTokens", result.getPromptTokens());
            usage.put("completionTokens", result.getCompletionTokens());
            done.put("usage", usage);
            done.put("availableCents", available);
            sendJson(ws, mapper, done);
        } catch (BusinessException ex) {
            sendJson(ws, mapper, error(ex.getCode(), ex.getMessage()));
        } catch (Exception ex) {
            sendJson(ws, mapper, error(ResultCode.SYSTEM_ERROR.getCode(), "对话失败"));
        } finally {
            busy.remove(busyKey);
        }
    }

    private static long resolveCatalogId(Map<String, Object> session, Long modelCatalogId) {
        if (modelCatalogId != null && modelCatalogId > 0) {
            return modelCatalogId;
        }
        Object raw = session.get("modelCatalogId");
        if (raw instanceof Number) {
            return ((Number) raw).longValue();
        }
        throw new BusinessException(ResultCode.PARAM_ERROR, "modelCatalogId 不能为空");
    }

    public void clearBusy(String wsId) {
        busy.remove(wsId);
    }

    private void maybeSetTitleFromFirstMessage(Map<String, Object> session, String text) {
        Object title = session.get("title");
        if (title != null && !"新对话".equals(String.valueOf(title))) {
            return;
        }
        String t = text.length() > 40 ? text.substring(0, 40) : text;
        chatSessionRepository.updateTitle(((Number) session.get("id")).longValue(), t);
    }

    private void pushDeltas(WebSocketSession ws,
                            com.fasterxml.jackson.databind.ObjectMapper mapper,
                            String assistant) throws IOException {
        int i = 0;
        int n = assistant.length();
        while (i < n) {
            int end = Math.min(i + CHUNK_CHARS, n);
            // 避免拆开 UTF-16 代理对
            if (end < n && Character.isHighSurrogate(assistant.charAt(end - 1))) {
                end++;
            }
            String piece = assistant.substring(i, end);
            Map<String, Object> delta = new HashMap<>();
            delta.put("type", "delta");
            delta.put("content", piece);
            sendJson(ws, mapper, delta);
            i = end;
            if (i < n && CHUNK_SLEEP_MS > 0) {
                try {
                    Thread.sleep(CHUNK_SLEEP_MS);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    }

    private static Map<String, Object> error(int code, String msg) {
        Map<String, Object> m = new HashMap<>();
        m.put("type", "error");
        m.put("code", code);
        m.put("msg", msg);
        return m;
    }

    private static void sendJson(WebSocketSession ws,
                                 com.fasterxml.jackson.databind.ObjectMapper mapper,
                                 Map<String, Object> payload) throws IOException {
        if (!ws.isOpen()) {
            return;
        }
        synchronized (ws) {
            ws.sendMessage(new TextMessage(mapper.writeValueAsString(payload)));
        }
    }
}
