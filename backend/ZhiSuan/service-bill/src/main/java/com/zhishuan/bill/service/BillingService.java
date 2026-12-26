package com.zhishuan.bill.service;

import com.zhishuan.bill.config.BillProperties;
import com.zhishuan.bill.repo.UsageRepository;
import com.zhishuan.bill.repo.UserAuthRepository;
import com.zhishuan.bill.repo.WalletRepository;
import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class BillingService {

    private static final BigDecimal MILLION = BigDecimal.valueOf(1_000_000L);

    /** 旧用户端 usage/mine 仅保留这些安全字段（不含 upstreamAmount/feeAmount/channelId/contractId）。 */
    private static final String[] USAGE_MINE_SAFE_FIELDS = {
            "id", "userId", "apiKeyId", "modelCatalogId", "modelCode", "promptTokens", "completionTokens",
            "userAmount", "source", "requestId", "status", "createdAt"
    };

    private final WalletRepository walletRepository;
    private final UsageRepository usageRepository;
    private final UserAuthRepository userAuthRepository;
    private final BillProperties billProperties;
    private final AlertService alertService;

    public BillingService(WalletRepository walletRepository,
                          UsageRepository usageRepository,
                          UserAuthRepository userAuthRepository,
                          BillProperties billProperties,
                          AlertService alertService) {
        this.walletRepository = walletRepository;
        this.usageRepository = usageRepository;
        this.userAuthRepository = userAuthRepository;
        this.billProperties = billProperties;
        this.alertService = alertService;
    }

    public Map<String, Object> walletMine(long userId) {
        Map<String, Object> m = new HashMap<>();
        m.put("userId", userId);
        m.put("availableCents", walletRepository.sumAvailableCents(userId));
        return m;
    }

    public List<Map<String, Object>> batchesMine(long userId) {
        return walletRepository.listBatches(userId);
    }

    public List<Map<String, Object>> ledgerMine(long userId, Integer limit) {
        return walletRepository.listLedger(userId, limit == null ? 50 : limit);
    }

    public List<Map<String, Object>> usageMine(long userId, Integer limit) {
        List<Map<String, Object>> rows = usageRepository.listByUser(userId, limit == null ? 50 : limit);
        List<Map<String, Object>> out = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            Map<String, Object> safe = new LinkedHashMap<>();
            for (String field : USAGE_MINE_SAFE_FIELDS) {
                if (row.containsKey(field)) {
                    safe.put(field, row.get(field));
                }
            }
            out.add(safe);
        }
        return out;
    }

    public List<Map<String, Object>> ledgerAdmin(Long userId, Integer limit) {
        return enrichNicknames(walletRepository.listLedgerAdmin(userId, limit == null ? 50 : limit));
    }

    public List<Map<String, Object>> usageAdmin(Long userId, Integer limit) {
        return enrichNicknames(usageRepository.listAdmin(userId, limit == null ? 50 : limit));
    }

    private List<Map<String, Object>> enrichNicknames(List<Map<String, Object>> rows) {
        if (rows == null || rows.isEmpty()) {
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

    @Transactional
    public Map<String, Object> registerGift(long userId) {
        long cents = billProperties.getRegisterGiftCents();
        if (cents <= 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "注册赠金配置无效");
        }
        long batchId = walletRepository.insertBatch(
                userId, "REGISTER_GIFT", cents, true, null, "注册赠送"
        );
        long after = walletRepository.sumAvailableCents(userId);
        walletRepository.insertLedger(
                userId, batchId, cents, after, "REGISTER_GIFT", String.valueOf(userId), "注册赠送"
        );
        alertService.evaluateAfterBalanceChange(userId);
        Map<String, Object> m = new HashMap<>();
        m.put("userId", userId);
        m.put("batchId", batchId);
        m.put("amountCents", cents);
        m.put("availableCents", after);
        return m;
    }

    @Transactional
    public Map<String, Object> grant(long userId, long amountCents, boolean permanent,
                                   LocalDateTime expireAt, String remark, String sourceType) {
        if (amountCents <= 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "发放金额须为正数");
        }
        requireRemark(remark);
        if (!permanent && expireAt == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "非永久发放须指定过期时间");
        }
        String type = StringUtils.hasText(sourceType) ? sourceType.trim() : "ADMIN_GRANT";
        long batchId = walletRepository.insertBatch(userId, type, amountCents, permanent, expireAt, remark.trim());
        long after = walletRepository.sumAvailableCents(userId);
        walletRepository.insertLedger(userId, batchId, amountCents, after, type, String.valueOf(batchId), remark.trim());
        alertService.evaluateAfterBalanceChange(userId);
        Map<String, Object> m = new HashMap<>();
        m.put("userId", userId);
        m.put("batchId", batchId);
        m.put("amountCents", amountCents);
        m.put("availableCents", after);
        return m;
    }

    @Transactional
    public Map<String, Object> deduct(long userId, long amountCents, String remark, String bizType) {
        if (amountCents <= 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "扣减金额须为正数");
        }
        requireRemark(remark);
        String type = StringUtils.hasText(bizType) ? bizType.trim() : "ADMIN_DEDUCT";
        try {
            long after = walletRepository.deductAvailable(userId, amountCents, type, String.valueOf(userId), remark.trim());
            alertService.evaluateAfterBalanceChange(userId);
            Map<String, Object> m = new HashMap<>();
            m.put("userId", userId);
            m.put("amountCents", -amountCents);
            m.put("availableCents", after);
            return m;
        } catch (IllegalStateException ex) {
            throw new BusinessException(ResultCode.BALANCE_NOT_ENOUGH);
        }
    }

    @Transactional
    public Map<String, Object> adjust(long userId, long amountCents, boolean permanent,
                                      LocalDateTime expireAt, String remark) {
        if (amountCents == 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "金额不能为 0");
        }
        if (amountCents > 0) {
            return grant(userId, amountCents, permanent, expireAt, remark, "ADMIN_GRANT");
        }
        return deduct(userId, -amountCents, remark, "ADMIN_DEDUCT");
    }

    @Transactional
    public Map<String, Object> rechargeMock(long userId, long amountCents, boolean permanent, LocalDateTime expireAt) {
        if (amountCents <= 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "充值金额须为正数");
        }
        return grant(userId, amountCents, permanent, expireAt, "用户假充值", "RECHARGE_MOCK");
    }

    @Transactional
    public Map<String, Object> chargeUsage(long userId, Long apiKeyId, Long modelCatalogId, String modelCode,
                                           Long channelId, Long contractId,
                                           int promptTokens, int completionTokens,
                                           long priceIn, long priceOut, long costIn, long costOut,
                                           String source, String requestId) {
        if (!StringUtils.hasText(requestId)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "requestId 不能为空");
        }
        if (!StringUtils.hasText(modelCode)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "modelCode 不能为空");
        }
        if (promptTokens < 0 || completionTokens < 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "token 不能为负");
        }
        if (priceIn < 0 || priceOut < 0 || costIn < 0 || costOut < 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "价格不能为负");
        }
        String src = StringUtils.hasText(source) ? source.trim() : "API";

        Map<String, Object> existing = usageRepository.findByRequestId(requestId.trim());
        if (existing != null) {
            Map<String, Object> replay = new HashMap<>(existing);
            replay.put("idempotent", true);
            replay.put("availableCents", walletRepository.sumAvailableCents(userId));
            return replay;
        }

        long userAmount = calcAmount(promptTokens, completionTokens, priceIn, priceOut);
        long upstreamAmount = calcAmount(promptTokens, completionTokens, costIn, costOut);
        long feeAmount = userAmount - upstreamAmount;

        long usageId;
        long after;
        try {
            after = walletRepository.deductAvailable(
                    userId, userAmount, "USAGE", requestId.trim(), "模型调用扣费"
            );
            usageId = usageRepository.insert(
                    userId, apiKeyId, modelCatalogId, modelCode.trim(),
                    channelId, contractId, promptTokens, completionTokens,
                    userAmount, upstreamAmount, feeAmount, src, requestId.trim(), 1
            );
        } catch (IllegalStateException ex) {
            throw new BusinessException(ResultCode.BALANCE_NOT_ENOUGH);
        }

        alertService.evaluateAfterBalanceChange(userId);
        Map<String, Object> row = usageRepository.findById(usageId);
        Map<String, Object> out = new HashMap<>(row);
        out.put("idempotent", false);
        out.put("availableCents", after);
        return out;
    }

    public long available(long userId) {
        return walletRepository.sumAvailableCents(userId);
    }

    /** 分/百万token：round(tokens/1e6 * price) */
    static long calcAmount(int promptTokens, int completionTokens, long priceIn, long priceOut) {
        BigDecimal in = BigDecimal.valueOf(promptTokens)
                .multiply(BigDecimal.valueOf(priceIn))
                .divide(MILLION, 0, RoundingMode.HALF_UP);
        BigDecimal out = BigDecimal.valueOf(completionTokens)
                .multiply(BigDecimal.valueOf(priceOut))
                .divide(MILLION, 0, RoundingMode.HALF_UP);
        return in.add(out).longValue();
    }

    private static void requireRemark(String remark) {
        if (!StringUtils.hasText(remark)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "原因必填");
        }
        if (remark.trim().length() > 255) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "原因过长");
        }
    }
}
