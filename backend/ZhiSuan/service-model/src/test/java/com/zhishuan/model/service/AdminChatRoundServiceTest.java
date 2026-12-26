package com.zhishuan.model.service;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.model.repo.ChatMessageRepository;
import com.zhishuan.model.repo.ChatSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminChatRoundServiceTest {

    private ChatMessageRepository chatMessageRepository;
    private ChatSessionRepository chatSessionRepository;
    private AdminChatRoundService service;

    @BeforeEach
    void setUp() {
        chatMessageRepository = mock(ChatMessageRepository.class);
        chatSessionRepository = mock(ChatSessionRepository.class);
        service = new AdminChatRoundService(chatMessageRepository, chatSessionRepository);
    }

    @Test
    void blankRequestIdIsParamError() {
        for (String blank : Arrays.asList(null, "", "   ")) {
            BusinessException ex = assertThrows(BusinessException.class, () -> service.getRound(blank));
            assertEquals(ResultCode.PARAM_ERROR.getCode(), ex.getCode());
        }
        verify(chatMessageRepository, never()).listRoundByRequestId(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void noMessagesReturnsFoundFalseSessionNullAndEmptyList() {
        when(chatMessageRepository.listRoundByRequestId("chat-missing")).thenReturn(Collections.emptyList());

        Map<String, Object> out = service.getRound(" chat-missing ");

        assertEquals("chat-missing", out.get("requestId"));
        assertEquals(Boolean.FALSE, out.get("found"));
        assertNull(out.get("session"));
        assertTrue(((List<?>) out.get("messages")).isEmpty());
        verify(chatSessionRepository, never()).findById(anyLong());
    }

    @Test
    void foundRoundReturnsOnlySafeSessionAndMessageFields() {
        Map<String, Object> userRow = messageRow(45L, 5L, "user", "用户问题", "mock",
                LocalDateTime.of(2026, 12, 26, 10, 0));
        Map<String, Object> assistantRow = messageRow(46L, 5L, "assistant", "助手回答", "mock",
                LocalDateTime.of(2026, 12, 26, 10, 0, 2));
        when(chatMessageRepository.listRoundByRequestId("chat-abc")).thenReturn(Arrays.asList(assistantRow, userRow));

        Map<String, Object> session = new HashMap<>();
        session.put("id", 5L);
        session.put("title", "测试会话");
        session.put("userId", 1L);
        session.put("modelCatalogId", 3L);
        session.put("modelCode", "mock");
        session.put("createdAt", LocalDateTime.of(2026, 12, 26, 9, 0));
        session.put("updatedAt", LocalDateTime.of(2026, 12, 26, 10, 0));
        when(chatSessionRepository.findById(5L)).thenReturn(session);

        Map<String, Object> out = service.getRound("chat-abc");

        assertEquals("chat-abc", out.get("requestId"));
        assertEquals(Boolean.TRUE, out.get("found"));
        Map<?, ?> sessionOut = (Map<?, ?>) out.get("session");
        assertEquals(Arrays.asList("id", "title", "userId", "modelCatalogId", "modelCode"),
                new ArrayList<>(sessionOut.keySet()));
        assertEquals(5L, sessionOut.get("id"));
        assertEquals("测试会话", sessionOut.get("title"));

        List<?> messages = (List<?>) out.get("messages");
        assertEquals(2, messages.size());
        // 保持 repository 返回顺序（SQL ORDER BY id ASC 由集成验证覆盖）
        Map<?, ?> first = (Map<?, ?>) messages.get(0);
        assertEquals(Arrays.asList("id", "role", "content", "modelCode", "createdAt"),
                new ArrayList<>(first.keySet()));
        assertEquals(46L, first.get("id"));
        assertEquals("assistant", first.get("role"));
        assertEquals("助手回答", first.get("content"));
        // token 数、sessionId、requestId 等不在契约里的字段不得进入响应
        assertFalse(first.containsKey("tokenIn"));
        assertFalse(first.containsKey("tokenOut"));
        assertFalse(first.containsKey("sessionId"));
        assertFalse(first.containsKey("requestId"));
    }

    @Test
    void systemRowsStayInvisibleEvenIfRepositoryReturnsThem() {
        Map<String, Object> systemRow = messageRow(1L, 5L, "system", "完整提示词/密钥", "mock",
                LocalDateTime.of(2026, 12, 26, 10, 0));
        Map<String, Object> userRow = messageRow(2L, 5L, "user", "你好", "mock",
                LocalDateTime.of(2026, 12, 26, 10, 0));
        when(chatMessageRepository.listRoundByRequestId("chat-sys")).thenReturn(Arrays.asList(systemRow, userRow));
        when(chatSessionRepository.findById(5L)).thenReturn(Collections.singletonMap("id", 5L));

        Map<String, Object> out = service.getRound("chat-sys");

        List<?> messages = (List<?>) out.get("messages");
        assertEquals(1, messages.size());
        assertEquals("user", ((Map<?, ?>) messages.get(0)).get("role"));
        assertFalse(String.valueOf(out).contains("完整提示词"));
    }

    @Test
    void messagesWithMissingSessionStillReportFoundAndNullSession() {
        Map<String, Object> userRow = messageRow(2L, 99L, "user", "你好", "mock",
                LocalDateTime.of(2026, 12, 26, 10, 0));
        when(chatMessageRepository.listRoundByRequestId("chat-no-session"))
                .thenReturn(Collections.singletonList(userRow));
        when(chatSessionRepository.findById(99L)).thenReturn(null);

        Map<String, Object> out = service.getRound("chat-no-session");

        assertEquals(Boolean.TRUE, out.get("found"));
        assertNull(out.get("session"));
        assertEquals(1, ((List<?>) out.get("messages")).size());
    }

    private static Map<String, Object> messageRow(long id, long sessionId, String role, String content,
                                                  String modelCode, LocalDateTime createdAt) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        row.put("sessionId", sessionId);
        row.put("modelCatalogId", 3L);
        row.put("modelCode", modelCode);
        row.put("role", role);
        row.put("content", content);
        row.put("tokenIn", 100);
        row.put("tokenOut", 50);
        row.put("requestId", "chat-abc");
        row.put("createdAt", createdAt);
        return row;
    }
}
