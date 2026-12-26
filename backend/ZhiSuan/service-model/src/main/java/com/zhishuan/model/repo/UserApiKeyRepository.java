package com.zhishuan.model.repo;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

@Repository
public class UserApiKeyRepository {

    private final JdbcTemplate jdbc;

    private static final RowMapper<Map<String, Object>> MAPPER = (rs, i) -> {
        Map<String, Object> m = new HashMap<>();
        m.put("id", rs.getLong("id"));
        m.put("userId", rs.getLong("user_id"));
        m.put("title", rs.getString("title"));
        m.put("remark", rs.getString("remark"));
        m.put("keyPrefix", rs.getString("key_prefix"));
        m.put("status", rs.getInt("status"));
        m.put("createdAt", rs.getTimestamp("created_at").toLocalDateTime());
        m.put("updatedAt", rs.getTimestamp("updated_at").toLocalDateTime());
        return m;
    };

    public UserApiKeyRepository(JdbcTemplate modelJdbcTemplate) {
        this.jdbc = modelJdbcTemplate;
    }

    public List<Map<String, Object>> listByUser(long userId) {
        return jdbc.query(
                "SELECT id, user_id, title, remark, key_prefix, status, created_at, updated_at "
                        + "FROM zs_user_api_key WHERE user_id=? ORDER BY id DESC",
                MAPPER, userId
        );
    }

    public List<Map<String, Object>> listAdmin(Long userId, Integer status, int limit) {
        StringBuilder sql = new StringBuilder(
                "SELECT id, user_id, title, remark, key_prefix, status, created_at, updated_at "
                        + "FROM zs_user_api_key WHERE 1=1"
        );
        List<Object> args = new ArrayList<>();
        if (userId != null) {
            sql.append(" AND user_id=?");
            args.add(userId);
        }
        if (status != null) {
            sql.append(" AND status=?");
            args.add(status);
        }
        sql.append(" ORDER BY id DESC LIMIT ?");
        args.add(Math.max(1, Math.min(limit, 200)));
        return jdbc.query(sql.toString(), MAPPER, args.toArray());
    }

    /**
     * 管理端 Key 查询的候选集：只应用 userId / userQ 命中的 userIds / q（title、keyPrefix 模糊）。
     * status 与 usageState 由服务层在拿到 bill 用量汇总后过滤（counts 各自忽略其中一个条件）。
     */
    public List<Map<String, Object>> listForQuery(Long userId, Collection<Long> userIds, String q) {
        StringBuilder sql = new StringBuilder(
                "SELECT id, user_id, title, remark, key_prefix, status, created_at, updated_at "
                        + "FROM zs_user_api_key WHERE 1=1"
        );
        List<Object> args = new ArrayList<>();
        if (userId != null) {
            sql.append(" AND user_id=?");
            args.add(userId);
        }
        if (userIds != null) {
            if (userIds.isEmpty()) {
                return new ArrayList<>();
            }
            StringBuilder marks = new StringBuilder();
            for (int i = 0; i < userIds.size(); i++) {
                if (i > 0) {
                    marks.append(",");
                }
                marks.append("?");
            }
            sql.append(" AND user_id IN (").append(marks).append(")");
            args.addAll(userIds);
        }
        if (StringUtils.hasText(q)) {
            String like = "%" + escapeLike(q.trim()) + "%";
            sql.append(" AND (title LIKE ? ESCAPE '!' OR key_prefix LIKE ? ESCAPE '!')");
            args.add(like);
            args.add(like);
        }
        sql.append(" ORDER BY id DESC");
        return jdbc.query(sql.toString(), MAPPER, args.toArray());
    }

    /** usage 页 Key 选择器：userId / title、keyPrefix 模糊，按 id DESC。 */
    public List<Map<String, Object>> listOptions(Long userId, String q, int limit) {
        StringBuilder sql = new StringBuilder(
                "SELECT id, user_id, title, remark, key_prefix, status, created_at, updated_at "
                        + "FROM zs_user_api_key WHERE 1=1"
        );
        List<Object> args = new ArrayList<>();
        if (userId != null) {
            sql.append(" AND user_id=?");
            args.add(userId);
        }
        if (StringUtils.hasText(q)) {
            String like = "%" + escapeLike(q.trim()) + "%";
            sql.append(" AND (title LIKE ? ESCAPE '!' OR key_prefix LIKE ? ESCAPE '!')");
            args.add(like);
            args.add(like);
        }
        sql.append(" ORDER BY id DESC LIMIT ?");
        args.add(limit);
        return jdbc.query(sql.toString(), MAPPER, args.toArray());
    }

    private static String escapeLike(String q) {
        return q.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    public Map<String, Object> findById(long id) {
        List<Map<String, Object>> list = jdbc.query(
                "SELECT id, user_id, title, remark, key_prefix, status, created_at, updated_at "
                        + "FROM zs_user_api_key WHERE id=?",
                MAPPER, id
        );
        return list.isEmpty() ? null : list.get(0);
    }

    public Map<String, Object> findByHash(String keyHash) {
        List<Map<String, Object>> list = jdbc.query(
                "SELECT id, user_id, title, remark, key_prefix, status, created_at, updated_at "
                        + "FROM zs_user_api_key WHERE key_hash=?",
                MAPPER, keyHash
        );
        return list.isEmpty() ? null : list.get(0);
    }

    public int countByUser(long userId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(1) FROM zs_user_api_key WHERE user_id=?",
                Integer.class, userId
        );
        return n == null ? 0 : n;
    }

    public long insert(long userId, String title, String remark, String keyPrefix, String keyHash, int status) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO zs_user_api_key (user_id, title, remark, key_prefix, key_hash, status) VALUES (?,?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setLong(1, userId);
            ps.setString(2, title);
            ps.setString(3, remark);
            ps.setString(4, keyPrefix);
            ps.setString(5, keyHash);
            ps.setInt(6, status);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0L : key.longValue();
    }

    public int updateMeta(long id, String title, String remark) {
        return jdbc.update("UPDATE zs_user_api_key SET title=?, remark=? WHERE id=?", title, remark, id);
    }

    public int resetSecret(long id, String keyPrefix, String keyHash) {
        return jdbc.update(
                "UPDATE zs_user_api_key SET key_prefix=?, key_hash=? WHERE id=?",
                keyPrefix, keyHash, id
        );
    }

    public int updateStatus(long id, int status) {
        return jdbc.update("UPDATE zs_user_api_key SET status=? WHERE id=?", status, id);
    }

    public int deleteById(long id) {
        return jdbc.update("DELETE FROM zs_user_api_key WHERE id=?", id);
    }

    public static String hashKey(String rawKey) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] dig = md.digest(rawKey.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(dig);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
