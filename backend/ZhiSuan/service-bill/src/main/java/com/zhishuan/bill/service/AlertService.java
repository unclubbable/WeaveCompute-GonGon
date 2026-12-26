package com.zhishuan.bill.service;

import com.zhishuan.bill.config.AlertProperties;
import com.zhishuan.bill.repo.AlertPrefRepository;
import com.zhishuan.bill.repo.AlertRepository;
import com.zhishuan.bill.repo.UserAuthRepository;
import com.zhishuan.bill.repo.WalletRepository;
import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 余额预警：解析生效阈值、评估写库、站内/管理查询与确认。
 * MQ 外发见 {@link AlertNotifyService}（可选，与 HTTP 无关）。
 */
@Service
public class AlertService {

    private static final long MAX_THRESHOLD_CENTS = 1_000_000_00L; // 100 万元

    private final AlertProperties alertProperties;
    private final AlertRepository alertRepository;
    private final AlertPrefRepository alertPrefRepository;
    private final WalletRepository walletRepository;
    private final AlertNotifyService alertNotifyService;
    private final UserAuthRepository userAuthRepository;

    public AlertService(AlertProperties alertProperties,
                        AlertRepository alertRepository,
                        AlertPrefRepository alertPrefRepository,
                        WalletRepository walletRepository,
                        AlertNotifyService alertNotifyService,
                        UserAuthRepository userAuthRepository) {
        this.alertProperties = alertProperties;
        this.alertRepository = alertRepository;
        this.alertPrefRepository = alertPrefRepository;
        this.walletRepository = walletRepository;
        this.alertNotifyService = alertNotifyService;
        this.userAuthRepository = userAuthRepository;
    }

    /** 生效阈值：用户自设优先，否则平台默认。 */
    public long resolveThresholdCents(long userId) {
        Long custom = alertPrefRepository.findThresholdCents(userId);
        if (custom != null && custom > 0) {
            return custom;
        }
        long def = alertProperties.getThresholdCents();
        return Math.max(0, def);
    }

    public Map<String, Object> thresholdMine(long userId) {
        Long custom = alertPrefRepository.findThresholdCents(userId);
        long effective = resolveThresholdCents(userId);
        Map<String, Object> m = new HashMap<>();
        m.put("userId", userId);
        m.put("customThresholdCents", custom);
        m.put("defaultThresholdCents", alertProperties.getThresholdCents());
        m.put("effectiveThresholdCents", effective);
        m.put("usingCustom", custom != null);
        return m;
    }

    @Transactional
    public Map<String, Object> setThreshold(long userId, long thresholdCents) {
        if (thresholdCents < 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "阈值至少 1 分");
        }
        if (thresholdCents > MAX_THRESHOLD_CENTS) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "阈值过大");
        }
        alertPrefRepository.upsert(userId, thresholdCents);
        evaluateAfterBalanceChange(userId);
        return thresholdMine(userId);
    }

    @Transactional
    public Map<String, Object> resetThreshold(long userId) {
        alertPrefRepository.delete(userId);
        evaluateAfterBalanceChange(userId);
        return thresholdMine(userId);
    }

    /**
     * 扣费/入账后评估：低于【该用户生效阈值】且无未处理单则新建；恢复则自动关闭。
     */
    public void evaluateAfterBalanceChange(long userId) {
        long threshold = resolveThresholdCents(userId);
        if (threshold < 0) {
            return;
        }
        long available = walletRepository.sumAvailableCents(userId);
        if (available >= threshold) {
            if (alertRepository.hasOpen(userId)) {
                alertRepository.autoAckOpen(userId, " |余额已恢复自动关闭");
            }
            return;
        }
        if (alertRepository.hasOpen(userId)) {
            return;
        }
        long alertId = alertRepository.insert(
                userId, available, threshold, AlertRepository.NOTIFY_PENDING, "可用余额低于阈值"
        );
        boolean sent = alertNotifyService.publishBalanceLow(alertId, userId, available, threshold);
        alertRepository.updateNotifyStatus(
                alertId, sent ? AlertRepository.NOTIFY_SENT : AlertRepository.NOTIFY_SKIPPED
        );
    }

    public List<Map<String, Object>> listAdmin(Long userId, Integer status, Integer limit) {
        List<Map<String, Object>> rows = alertRepository.listAdmin(userId, status, limit == null ? 50 : limit);
        if (rows.isEmpty()) {
            return rows;
        }
        Set<Long> ids = new HashSet<>();
        for (Map<String, Object> row : rows) {
            Object raw = row.get("userId");
            if (raw instanceof Number) {
                ids.add(((Number) raw).longValue());
            }
        }
        Map<Long, String> names = userAuthRepository.mapDisplayNames(ids);
        List<Map<String, Object>> out = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            Map<String, Object> copy = new HashMap<>(row);
            Object raw = row.get("userId");
            if (raw instanceof Number) {
                long uid = ((Number) raw).longValue();
                String name = names.get(uid);
                copy.put("nickname", StringUtils.hasText(name) ? name : ("用户" + uid));
            }
            out.add(copy);
        }
        return out;
    }

    public List<Map<String, Object>> listMine(long userId, Integer limit) {
        return alertRepository.listMine(userId, limit == null ? 20 : limit);
    }

    @Transactional
    public Map<String, Object> ack(long id) {
        Map<String, Object> row = alertRepository.findById(id);
        if (row == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "预警不存在");
        }
        if (((Number) row.get("status")).intValue() == AlertRepository.STATUS_ACKED) {
            return row;
        }
        if (alertRepository.ack(id) != 1) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "确认失败");
        }
        return alertRepository.findById(id);
    }
}
