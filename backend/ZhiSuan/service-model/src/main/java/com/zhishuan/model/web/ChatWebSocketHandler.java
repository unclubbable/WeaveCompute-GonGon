package com.zhishuan.model.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhishuan.model.security.ChatWsHandshakeInterceptor;
import com.zhishuan.model.service.ChatStreamService;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class ChatWebSocketHandler extends TextWebSocketHandler {

    private final ChatStreamService chatStreamService;
    private final ObjectMapper objectMapper;

    public ChatWebSocketHandler(ChatStreamService chatStreamService, ObjectMapper objectMapper) {
        this.chatStreamService = chatStreamService;
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        Map<String, Object> ready = new HashMap<>();
        ready.put("type", "ready");
        session.sendMessage(new TextMessage(objectMapper.writeValueAsString(ready)));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        Object uidObj = session.getAttributes().get(ChatWsHandshakeInterceptor.ATTR_USER_ID);
        if (!(uidObj instanceof Long)) {
            sendError(session, 4010, "未登录");
            session.close(CloseStatus.NOT_ACCEPTABLE);
            return;
        }
        long userId = (Long) uidObj;

        Map<?, ?> body;
        try {
            body = objectMapper.readValue(message.getPayload(), Map.class);
        } catch (Exception ex) {
            sendError(session, 4000, "消息格式错误");
            return;
        }

        String type = body.get("type") == null ? "" : String.valueOf(body.get("type")).trim();
        if ("ping".equalsIgnoreCase(type)) {
            Map<String, Object> pong = new HashMap<>();
            pong.put("type", "pong");
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(pong)));
            return;
        }
        if (!"chat".equalsIgnoreCase(type)) {
            sendError(session, 4000, "未知 type，仅支持 chat / ping");
            return;
        }

        Long sessionId = asLong(body.get("sessionId"));
        if (sessionId == null || sessionId <= 0) {
            sendError(session, 4000, "sessionId 不能为空");
            return;
        }
        Long modelCatalogId = asLong(body.get("modelCatalogId"));
        if (modelCatalogId == null) {
            modelCatalogId = asLong(body.get("model_catalog_id"));
        }
        String content = body.get("content") == null ? null : String.valueOf(body.get("content"));
        Object attachmentRaw = body.get("attachmentIds");
        if (attachmentRaw == null) attachmentRaw = body.get("attachment_ids");
        List<Long> attachmentIds;
        try {
            attachmentIds = asLongList(attachmentRaw);
        } catch (IllegalArgumentException ex) {
            sendError(session, 4000, "attachmentIds 格式错误");
            return;
        }
        Double temperature = asDouble(body.get("temperature"));
        Integer maxTokens = asInteger(body.get("maxTokens"));
        if (maxTokens == null) {
            maxTokens = asInteger(body.get("max_tokens"));
        }

        chatStreamService.handleChat(
                session, userId, sessionId, modelCatalogId, content, attachmentIds, temperature, maxTokens, objectMapper
        );
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        chatStreamService.clearBusy(session.getId());
    }

    private void sendError(WebSocketSession session, int code, String msg) throws Exception {
        Map<String, Object> m = new HashMap<>();
        m.put("type", "error");
        m.put("code", code);
        m.put("msg", msg);
        if (session.isOpen()) {
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(m)));
        }
    }

    private static Long asLong(Object v) {
        if (v instanceof Number) {
            return ((Number) v).longValue();
        }
        if (v == null || !StringUtils.hasText(String.valueOf(v))) {
            return null;
        }
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static List<Long> asLongList(Object value) {
        if (value == null) return new ArrayList<>();
        if (!(value instanceof List<?>)) throw new IllegalArgumentException("not a list");
        List<Long> out = new ArrayList<>();
        for (Object item : (List<?>) value) {
            Long id = asLong(item);
            if (id == null || id <= 0 || out.contains(id)) throw new IllegalArgumentException("invalid id");
            out.add(id);
        }
        return out;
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
