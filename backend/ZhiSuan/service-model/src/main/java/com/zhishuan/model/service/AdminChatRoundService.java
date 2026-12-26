package com.zhishuan.model.service;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.model.repo.ChatMessageRepository;
import com.zhishuan.model.repo.ChatSessionRepository;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理端按调用 request_id 查看一轮问答。
 * 只返回 user / assistant 的正文与安全字段；system 内容、密钥、完整 prompt 不进入响应。
 */
@Service
public class AdminChatRoundService {

    private final ChatMessageRepository chatMessageRepository;
    private final ChatSessionRepository chatSessionRepository;

    public AdminChatRoundService(ChatMessageRepository chatMessageRepository,
                                 ChatSessionRepository chatSessionRepository) {
        this.chatMessageRepository = chatMessageRepository;
        this.chatSessionRepository = chatSessionRepository;
    }

    public Map<String, Object> getRound(String requestId) {
        if (!StringUtils.hasText(requestId)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "requestId 不能为空");
        }
        String rid = requestId.trim();
        List<Map<String, Object>> rows = chatMessageRepository.listRoundByRequestId(rid);
        List<Map<String, Object>> messages = new ArrayList<>();
        Long sessionId = null;
        if (rows != null) {
            for (Map<String, Object> row : rows) {
                Object role = row.get("role");
                // SQL 已限定 role IN ('user','assistant')；此处再挡一层，任何其它角色都不返回。
                if (!"user".equals(role) && !"assistant".equals(role)) {
                    continue;
                }
                if (sessionId == null) {
                    sessionId = asLong(row.get("sessionId"));
                }
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", asLong(row.get("id")));
                m.put("role", role);
                m.put("content", row.get("content"));
                m.put("modelCode", row.get("modelCode"));
                m.put("createdAt", row.get("createdAt"));
                messages.add(m);
            }
        }

        Map<String, Object> sessionOut = null;
        if (!messages.isEmpty() && sessionId != null) {
            Map<String, Object> session = chatSessionRepository.findById(sessionId);
            if (session != null) {
                sessionOut = new LinkedHashMap<>();
                sessionOut.put("id", asLong(session.get("id")));
                sessionOut.put("title", session.get("title"));
                sessionOut.put("userId", asLong(session.get("userId")));
                sessionOut.put("modelCatalogId", asLong(session.get("modelCatalogId")));
                sessionOut.put("modelCode", session.get("modelCode"));
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("requestId", rid);
        out.put("found", !messages.isEmpty());
        out.put("session", sessionOut);
        out.put("messages", messages);
        return out;
    }

    /**
     * 只读会话：给出会话本身和其中已保存的 user/assistant 全文（用于 ?sessionId= 深链）。
     * 系统消息、密钥与内部字段一律不返回。最多返回最近 500 条（与用户历史列表同上限）。
     */
    public Map<String, Object> getSession(Long sessionId) {
        if (sessionId == null || sessionId <= 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "sessionId 不合法");
        }
        Map<String, Object> session = chatSessionRepository.findById(sessionId);
        Map<String, Object> sessionOut = null;
        if (session != null) {
            sessionOut = new LinkedHashMap<>();
            sessionOut.put("id", asLong(session.get("id")));
            sessionOut.put("title", session.get("title"));
            sessionOut.put("userId", asLong(session.get("userId")));
            sessionOut.put("modelCatalogId", asLong(session.get("modelCatalogId")));
            sessionOut.put("modelCode", session.get("modelCode"));
        }
        List<Map<String, Object>> messages = new ArrayList<>();
        if (session != null) {
            List<Map<String, Object>> rows = chatMessageRepository.listBySession(sessionId, 500);
            if (rows != null) {
                for (Map<String, Object> row : rows) {
                    Object role = row.get("role");
                    if (!"user".equals(role) && !"assistant".equals(role)) {
                        continue;
                    }
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", asLong(row.get("id")));
                    m.put("role", role);
                    m.put("content", row.get("content"));
                    m.put("modelCode", row.get("modelCode"));
                    m.put("createdAt", row.get("createdAt"));
                    messages.add(m);
                }
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("sessionId", sessionId);
        out.put("found", !messages.isEmpty());
        out.put("session", sessionOut);
        out.put("messages", messages);
        return out;
    }

    private static long asLong(Object v) {
        if (v instanceof Number) {
            return ((Number) v).longValue();
        }
        if (v == null) {
            return 0L;
        }
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }
}
