package com.zhishuan.bill.repo;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Repository
public class UserAuthRepository {

    private final JdbcTemplate userJdbcTemplate;

    public UserAuthRepository(@Qualifier("userJdbcTemplate") JdbcTemplate userJdbcTemplate) {
        this.userJdbcTemplate = userJdbcTemplate;
    }

    public Integer findUserStatus(long userId) {
        try {
            return userJdbcTemplate.queryForObject(
                    "SELECT status FROM zs_user WHERE id = ?", Integer.class, userId
            );
        } catch (EmptyResultDataAccessException ex) {
            return null;
        }
    }

    public String findPhone(long userId) {
        try {
            return userJdbcTemplate.queryForObject(
                    "SELECT phone FROM zs_user WHERE id = ?", String.class, userId
            );
        } catch (EmptyResultDataAccessException ex) {
            return null;
        }
    }

    /**
     * 用户关键字：ID 精确 / 昵称模糊 / 手机号模糊。q 为空返回空列表。
     * LIKE 中的 %、_、! 使用 ! 转义，避免通配滥用。
     */
    public List<Long> searchUserIds(String q) {
        if (!StringUtils.hasText(q)) {
            return Collections.emptyList();
        }
        String kw = q.trim();
        String like = "%" + kw.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT id FROM zs_user WHERE (");
        if (kw.matches("\\d{1,18}")) {
            sql.append("id = ? OR ");
            args.add(Long.parseLong(kw));
        }
        sql.append("nickname LIKE ? ESCAPE '!' OR phone LIKE ? ESCAPE '!') ORDER BY id ASC");
        args.add(like);
        args.add(like);
        return userJdbcTemplate.query(sql.toString(), (rs, i) -> rs.getLong(1), args.toArray());
    }

    /** userId → 展示名（优先 nickname，否则手机号）。 */
    public Map<Long, String> mapDisplayNames(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> ids = userIds.stream().filter(id -> id != null && id > 0).distinct().collect(Collectors.toList());
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        String marks = ids.stream().map(id -> "?").collect(Collectors.joining(","));
        List<Map<String, Object>> rows = userJdbcTemplate.queryForList(
                "SELECT id, nickname, phone FROM zs_user WHERE id IN (" + marks + ")",
                ids.toArray()
        );
        Map<Long, String> out = new HashMap<>();
        for (Map<String, Object> row : rows) {
            long id = ((Number) row.get("id")).longValue();
            String nickname = row.get("nickname") == null ? null : String.valueOf(row.get("nickname")).trim();
            String phone = row.get("phone") == null ? null : String.valueOf(row.get("phone")).trim();
            if (StringUtils.hasText(nickname)) {
                out.put(id, nickname);
            } else if (StringUtils.hasText(phone)) {
                out.put(id, phone);
            }
        }
        return out;
    }

    public boolean hasAdminRole(long userId) {
        Integer count = userJdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM zs_user_role WHERE user_id = ?", Integer.class, userId
        );
        return count != null && count > 0;
    }

    public List<String> listRoleCodes(long userId) {
        return userJdbcTemplate.query(
                "SELECT r.role_code FROM zs_user_role ur "
                        + "INNER JOIN zs_role r ON r.id = ur.role_id "
                        + "WHERE ur.user_id = ? ORDER BY r.id",
                (rs, rowNum) -> rs.getString("role_code"),
                userId
        );
    }

    public List<String> listPermCodes(long userId) {
        return userJdbcTemplate.query(
                "SELECT DISTINCT p.perm_code FROM zs_user_role ur "
                        + "INNER JOIN zs_role_permission rp ON rp.role_id = ur.role_id "
                        + "INNER JOIN zs_permission p ON p.id = rp.perm_id "
                        + "WHERE ur.user_id = ? ORDER BY p.perm_code",
                (rs, rowNum) -> rs.getString("perm_code"),
                userId
        );
    }
}
