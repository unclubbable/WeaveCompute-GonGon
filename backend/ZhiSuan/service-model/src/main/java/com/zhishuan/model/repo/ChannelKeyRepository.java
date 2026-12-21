package com.zhishuan.model.repo;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class ChannelKeyRepository {

    private final JdbcTemplate jdbc;

    private static final RowMapper<Map<String, Object>> MAPPER = (rs, i) -> {
        Map<String, Object> m = new HashMap<>();
        m.put("id", rs.getLong("id"));
        m.put("channelId", rs.getLong("channel_id"));
        m.put("keyMask", rs.getString("key_mask"));
        m.put("status", rs.getInt("status"));
        m.put("createdAt", rs.getTimestamp("created_at").toLocalDateTime());
        m.put("updatedAt", rs.getTimestamp("updated_at").toLocalDateTime());
        return m;
    };

    public ChannelKeyRepository(JdbcTemplate modelJdbcTemplate) {
        this.jdbc = modelJdbcTemplate;
    }

    public List<Map<String, Object>> listByChannel(long channelId) {
        return jdbc.query(
                "SELECT id, channel_id, key_mask, status, created_at, updated_at FROM zs_channel_key WHERE channel_id=? ORDER BY id DESC",
                MAPPER, channelId
        );
    }

    public Map<String, Object> findById(long id) {
        List<Map<String, Object>> list = jdbc.query(
                "SELECT id, channel_id, key_mask, status, created_at, updated_at FROM zs_channel_key WHERE id=?",
                MAPPER, id
        );
        return list.isEmpty() ? null : list.get(0);
    }

    /** 取渠道下第一把启用中的明文 Key（一期单渠道）。 */
    public String findActivePlainKey(long channelId) {
        List<String> list = jdbc.query(
                "SELECT key_cipher FROM zs_channel_key WHERE channel_id=? AND status=1 ORDER BY id ASC LIMIT 1",
                (rs, i) -> rs.getString(1),
                channelId
        );
        return list.isEmpty() ? null : list.get(0);
    }

    public long insert(long channelId, String keyCipher, String keyMask, int status) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO zs_channel_key (channel_id, key_cipher, key_mask, status) VALUES (?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setLong(1, channelId);
            ps.setString(2, keyCipher);
            ps.setString(3, keyMask);
            ps.setInt(4, status);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0L : key.longValue();
    }

    public int updateStatus(long id, int status) {
        return jdbc.update("UPDATE zs_channel_key SET status=? WHERE id=?", status, id);
    }
}
