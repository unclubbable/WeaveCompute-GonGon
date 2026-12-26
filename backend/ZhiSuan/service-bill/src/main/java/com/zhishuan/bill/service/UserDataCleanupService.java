package com.zhishuan.bill.service;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

/** 删除用户时清理该用户在账单库的全部业务数据（仅内部接口调用）。 */
@Service
public class UserDataCleanupService {

    private final JdbcTemplate jdbc;

    public UserDataCleanupService(@Qualifier("billJdbcTemplate") JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public Map<String, Object> deleteAll(long userId) {
        Map<String, Object> deleted = new LinkedHashMap<String, Object>();
        deleted.put("alerts", jdbc.update("DELETE FROM zs_balance_alert WHERE user_id = ?", userId));
        deleted.put("alertPref", jdbc.update("DELETE FROM zs_alert_pref WHERE user_id = ?", userId));
        deleted.put("ledger", jdbc.update("DELETE FROM zs_ledger WHERE user_id = ?", userId));
        deleted.put("usage", jdbc.update("DELETE FROM zs_model_usage WHERE user_id = ?", userId));
        deleted.put("payOrders", jdbc.update("DELETE FROM zs_pay_order WHERE user_id = ?", userId));
        deleted.put("batches", jdbc.update("DELETE FROM zs_balance_batch WHERE user_id = ?", userId));
        deleted.put("userId", userId);
        return deleted;
    }
}
