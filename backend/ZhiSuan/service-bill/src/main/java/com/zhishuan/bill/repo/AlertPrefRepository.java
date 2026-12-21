package com.zhishuan.bill.repo;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AlertPrefRepository {

    private final JdbcTemplate jdbc;

    public AlertPrefRepository(JdbcTemplate billJdbcTemplate) {
        this.jdbc = billJdbcTemplate;
    }

    public Long findThresholdCents(long userId) {
        try {
            return jdbc.queryForObject(
                    "SELECT threshold_cents FROM zs_alert_pref WHERE user_id=?",
                    Long.class, userId
            );
        } catch (EmptyResultDataAccessException ex) {
            return null;
        }
    }

    public void upsert(long userId, long thresholdCents) {
        int n = jdbc.update(
                "UPDATE zs_alert_pref SET threshold_cents=?, updated_at=NOW() WHERE user_id=?",
                thresholdCents, userId
        );
        if (n == 0) {
            jdbc.update(
                    "INSERT INTO zs_alert_pref (user_id, threshold_cents) VALUES (?,?)",
                    userId, thresholdCents
            );
        }
    }

    public int delete(long userId) {
        return jdbc.update("DELETE FROM zs_alert_pref WHERE user_id=?", userId);
    }
}
