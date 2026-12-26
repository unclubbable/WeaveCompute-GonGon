package com.zhishuan.model.service;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

/** 删除用户时清理该用户的 Key、对话会话与消息（仅内部接口调用）。 */
@Service
public class UserDataCleanupService {

    private final JdbcTemplate jdbc;

    public UserDataCleanupService(@Qualifier("modelJdbcTemplate") JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public Map<String, Object> deleteAll(long userId) {
        Map<String, Object> deleted = new LinkedHashMap<String, Object>();
        deleted.put("messages", jdbc.update(
                "DELETE m FROM zs_chat_message m INNER JOIN zs_chat_session s ON s.id = m.session_id WHERE s.user_id = ?",
                userId));
        deleted.put("sessions", jdbc.update("DELETE FROM zs_chat_session WHERE user_id = ?", userId));
        deleted.put("keys", jdbc.update("DELETE FROM zs_user_api_key WHERE user_id = ?", userId));
        deleted.put("userId", userId);
        return deleted;
    }
}
