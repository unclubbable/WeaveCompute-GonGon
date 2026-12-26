package com.zhishuan.bill.repo;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 账单查询筛选条件（由 service 层完成参数解析/校验后组装）。
 * qUserIds 为 null 表示无用户关键字筛选；空列表表示关键字无匹配用户（结果为空）。
 */
public final class BillFilters {

    private BillFilters() {
    }

    public static class Usage {
        public Long userId;
        public List<Long> qUserIds;
        public Long apiKeyId;
        public Long modelCatalogId;
        public String modelCode;
        public String source;
        public Long usageId;
        public LocalDateTime fromTime;
        public LocalDateTime toTime;
    }

    public static class Ledger {
        public Long userId;
        public List<Long> qUserIds;
        public String bizType;
        public String direction;
        public LocalDateTime fromTime;
        public LocalDateTime toTime;
        public Long minAmount;
        public Long maxAmount;
    }

    public static class Alert {
        public Long userId;
        public List<Long> qUserIds;
        public Integer status;
        public Integer notifyStatus;
        public LocalDateTime fromTime;
        public LocalDateTime toTime;
    }
}
