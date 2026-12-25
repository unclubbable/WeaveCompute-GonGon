package com.zhishuan.model.service;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.model.repo.CatalogRepository;
import com.zhishuan.model.repo.ChatMessageRepository;
import com.zhishuan.model.repo.ChatSessionRepository;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.ArrayList;

@Service
public class ChatSessionService {

    private final ChatSessionRepository chatSessionRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final CatalogRepository catalogRepository;
    private final ChatFileService chatFileService;

    public ChatSessionService(ChatSessionRepository chatSessionRepository,
                              ChatMessageRepository chatMessageRepository,
                              CatalogRepository catalogRepository,
                              ChatFileService chatFileService) {
        this.chatSessionRepository = chatSessionRepository;
        this.chatMessageRepository = chatMessageRepository;
        this.catalogRepository = catalogRepository;
        this.chatFileService = chatFileService;
    }

    public List<Map<String, Object>> listMine(long userId, int limit) {
        return chatSessionRepository.listByUser(userId, limit);
    }

    public Map<String, Object> create(long userId, long modelCatalogId, String titleRaw) {
        Map<String, Object> catalog = requireChatableCatalog(modelCatalogId);
        String modelCode = String.valueOf(catalog.get("modelCode"));
        String title = StringUtils.hasText(titleRaw) ? titleRaw.trim() : "新对话";
        if (title.length() > 128) {
            title = title.substring(0, 128);
        }
        long id = chatSessionRepository.insert(userId, title, modelCatalogId, modelCode);
        Map<String, Object> row = chatSessionRepository.findById(id);
        if (row == null) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "创建会话失败");
        }
        return row;
    }

    public Map<String, Object> requireOwnedSession(long userId, long sessionId) {
        Map<String, Object> session = chatSessionRepository.findById(sessionId);
        if (session == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "会话不存在");
        }
        if (((Number) session.get("userId")).longValue() != userId) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权访问该会话");
        }
        return session;
    }

    public List<Map<String, Object>> listMessages(long userId, long sessionId, int limit) {
        requireOwnedSession(userId, sessionId);
        List<Map<String, Object>> rows = chatMessageRepository.listBySession(sessionId, limit);
        List<Long> ids = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            ids.add(((Number) row.get("id")).longValue());
        }
        Map<Long, List<Map<String, Object>>> attachments = chatFileService.listForMessages(ids);
        for (Map<String, Object> row : rows) {
            long id = ((Number) row.get("id")).longValue();
            row.put("attachments", attachments.getOrDefault(id, new ArrayList<>()));
        }
        return rows;
    }

    public Map<String, Object> requireChatableCatalog(long modelCatalogId) {
        Map<String, Object> catalog = catalogRepository.findById(modelCatalogId);
        if (catalog == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "模型不存在");
        }
        if (((Number) catalog.get("status")).intValue() != 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "模型未上架");
        }
        if (((Number) catalog.get("visibleC")).intValue() != 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "模型不对 C 端开放");
        }
        if (((Number) catalog.get("chatEnabled")).intValue() != 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "模型未开放网页问答");
        }
        return catalog;
    }
}
