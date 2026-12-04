package com.zhishuan.user.repo;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class BillRepository {

    /** 注册赠金：6 元 = 600 分 */
    public static final long REGISTER_GIFT_CENTS = 600L;

    private final JdbcTemplate billJdbcTemplate;

    public BillRepository(@Qualifier("billJdbcTemplate") JdbcTemplate billJdbcTemplate) {
        this.billJdbcTemplate = billJdbcTemplate;
    }

    public void insertRegisterGift(long userId) {
        billJdbcTemplate.update(
                "INSERT INTO zs_balance_batch "
                        + "(user_id, source_type, original_amount, remain_amount, is_permanent, expire_at, remark, status) "
                        + "VALUES (?, 'REGISTER_GIFT', ?, ?, 1, NULL, '注册赠送', 1)",
                userId,
                REGISTER_GIFT_CENTS,
                REGISTER_GIFT_CENTS
        );
        billJdbcTemplate.update(
                "INSERT INTO zs_ledger "
                        + "(user_id, batch_id, change_amount, balance_after, biz_type, biz_id, remark) "
                        + "VALUES (?, NULL, ?, ?, 'REGISTER_GIFT', ?, '注册赠送')",
                userId,
                REGISTER_GIFT_CENTS,
                REGISTER_GIFT_CENTS,
                String.valueOf(userId)
        );
    }
}
