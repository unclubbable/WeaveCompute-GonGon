package com.zhishuan.model.service;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.model.client.BillClient;
import com.zhishuan.model.repo.UserAdminRepository;
import com.zhishuan.model.repo.UserApiKeyRepository;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class UserApiKeyService {

    private static final int MAX_KEYS_PER_USER = 20;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserApiKeyRepository userApiKeyRepository;
    private final UserAdminRepository userAdminRepository;
    private final BillClient billClient;

    public UserApiKeyService(UserApiKeyRepository userApiKeyRepository,
                             UserAdminRepository userAdminRepository,
                             BillClient billClient) {
        this.userApiKeyRepository = userApiKeyRepository;
        this.userAdminRepository = userAdminRepository;
        this.billClient = billClient;
    }

    public List<Map<String, Object>> listMine(long userId) {
        List<Map<String, Object>> rows = userApiKeyRepository.listByUser(userId);
        attachUsage(rows);
        return rows;
    }

    public List<Map<String, Object>> listAdmin(Long userId, Integer status, Integer limit) {
        int lim = limit == null ? 50 : limit;
        List<Map<String, Object>> rows = userApiKeyRepository.listAdmin(userId, status, lim);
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
        Map<Long, String> names = userAdminRepository.mapDisplayNames(ids);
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

    /**
     * 管理端 Key 列表 query：候选集（userId/userQ/q）→ 向 bill 取所有候选 Key 的用量汇总 →
     * 服务端 usageState 过滤、排序、分页；counts 的 all/enabled/disabled 应用 usageState 但不含 status，
     * used/neverUsed 应用 status 但不含 usageState。
     */
    public Map<String, Object> queryAdmin(Long userId,
                                          String userQ,
                                          Integer status,
                                          String usageState,
                                          String q,
                                          String sort,
                                          String order,
                                          Integer page,
                                          Integer pageSize) {
        int pageNo = page == null || page < 1 ? 1 : page;
        int size = pageSize == null ? 20 : Math.max(1, Math.min(pageSize, 100));
        if (status != null && status != 0 && status != 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "status 只能为 0 或 1");
        }
        String sortKey = normalizeSort(sort);
        boolean asc = normalizeAsc(order);
        String state = normalizeUsageState(usageState);
        String userKeyword = trimToNull(userQ);
        String keyKeyword = trimToNull(q);

        List<Long> matchedUserIds = null;
        if (userKeyword != null) {
            matchedUserIds = userAdminRepository.searchUserIds(userKeyword);
            if (matchedUserIds == null || matchedUserIds.isEmpty()) {
                return queryResult(new ArrayList<>(), 0, pageNo, size, 0, 0, 0, 0, 0);
            }
        }

        List<Map<String, Object>> candidates = userApiKeyRepository.listForQuery(userId, matchedUserIds, keyKeyword);
        if (candidates.isEmpty()) {
            return queryResult(new ArrayList<>(), 0, pageNo, size, 0, 0, 0, 0, 0);
        }

        Map<Long, Map<String, Object>> usages = loadUsage(idsOf(candidates));
        Set<Long> ownerIds = new HashSet<>();
        for (Map<String, Object> row : candidates) {
            ownerIds.add(asLong(row.get("userId")));
        }
        Map<Long, String> names = userAdminRepository.mapDisplayNames(ownerIds);

        int all = 0;
        int enabled = 0;
        int disabled = 0;
        int used = 0;
        int neverUsed = 0;
        List<KeyRow> matched = new ArrayList<>();
        for (Map<String, Object> row : candidates) {
            long keyId = asLong(row.get("id"));
            Map<String, Object> usage = usages.get(keyId);
            if (usage == null) {
                usage = BillClient.zeroKeyUsage();
            }
            KeyRow keyRow = KeyRow.of(row, usage, names);
            if (state == null || state.equals(keyRow.usageState)) {
                all++;
                if (keyRow.status == 1) {
                    enabled++;
                } else {
                    disabled++;
                }
            }
            if (status == null || status.intValue() == keyRow.status) {
                if ("USED".equals(keyRow.usageState)) {
                    used++;
                } else {
                    neverUsed++;
                }
            }
            boolean statusOk = status == null || status.intValue() == keyRow.status;
            boolean stateOk = state == null || state.equals(keyRow.usageState);
            if (statusOk && stateOk) {
                matched.add(keyRow);
            }
        }

        matched.sort(comparatorOf(sortKey, asc));
        int total = matched.size();
        int from = (int) Math.min((long) (pageNo - 1) * size, total);
        int to = Math.min(from + size, total);
        List<Map<String, Object>> items = new ArrayList<>(Math.max(0, to - from));
        for (KeyRow keyRow : matched.subList(from, to)) {
            items.add(keyRow.toItem());
        }
        return queryResult(items, total, pageNo, size, all, enabled, disabled, used, neverUsed);
    }

    /** usage 页 Key 选择器：id DESC，limit ≤ 100；只返回 id/userId/title/keyPrefix/status/nickname。 */
    public List<Map<String, Object>> keyOptions(String q, Long userId, Integer limit) {
        int lim = limit == null ? 50 : Math.max(1, Math.min(limit, 100));
        List<Map<String, Object>> rows = userApiKeyRepository.listOptions(userId, trimToNull(q), lim);
        if (rows.isEmpty()) {
            return new ArrayList<>();
        }
        Set<Long> ownerIds = new HashSet<>();
        for (Map<String, Object> row : rows) {
            ownerIds.add(asLong(row.get("userId")));
        }
        Map<Long, String> names = userAdminRepository.mapDisplayNames(ownerIds);
        List<Map<String, Object>> out = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            long uid = asLong(row.get("userId"));
            String name = names.get(uid);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", asLong(row.get("id")));
            item.put("userId", uid);
            item.put("title", row.get("title"));
            item.put("keyPrefix", row.get("keyPrefix"));
            item.put("status", row.get("status"));
            item.put("nickname", StringUtils.hasText(name) ? name : ("用户" + uid));
            out.add(item);
        }
        return out;
    }

    public Map<String, Object> create(long userId, String title, String remark) {
        requireTitle(title);
        if (userApiKeyRepository.countByUser(userId) >= MAX_KEYS_PER_USER) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "每个用户最多 " + MAX_KEYS_PER_USER + " 把 Key");
        }
        String raw = generateRawKey();
        String prefix = prefixOf(raw);
        String hash = UserApiKeyRepository.hashKey(raw);
        long id = userApiKeyRepository.insert(userId, title.trim(), emptyToNull(remark), prefix, hash, 1);
        Map<String, Object> row = requireOwned(id, userId);
        Map<String, Object> out = new HashMap<>(row);
        out.put("apiKey", raw);
        return out;
    }

    /** 管理端为指定用户新建 Key：先校验用户存在，再复用统一的 Key 生成逻辑。 */
    public Map<String, Object> createAdmin(Long userId, String title, String remark) {
        if (userId == null || userId <= 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请选择用户");
        }
        if (userAdminRepository.findUserStatus(userId) == null) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "用户不存在");
        }
        return create(userId, title, remark);
    }

    public Map<String, Object> updateMeta(long userId, long id, String title, String remark) {
        requireOwned(id, userId);
        requireTitle(title);
        userApiKeyRepository.updateMeta(id, title.trim(), emptyToNull(remark));
        return requireOwned(id, userId);
    }

    public Map<String, Object> reset(long userId, long id) {
        requireOwned(id, userId);
        String raw = generateRawKey();
        String prefix = prefixOf(raw);
        String hash = UserApiKeyRepository.hashKey(raw);
        userApiKeyRepository.resetSecret(id, prefix, hash);
        Map<String, Object> row = requireOwned(id, userId);
        Map<String, Object> out = new HashMap<>(row);
        out.put("apiKey", raw);
        return out;
    }

    public Map<String, Object> setStatusMine(long userId, long id, int status) {
        requireOwned(id, userId);
        if (status != 0 && status != 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "status 只能为 0 或 1");
        }
        userApiKeyRepository.updateStatus(id, status);
        return requireOwned(id, userId);
    }

    public Map<String, Object> setStatusAdmin(long id, int status) {
        Map<String, Object> row = userApiKeyRepository.findById(id);
        if (row == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "Key 不存在");
        }
        if (status != 0 && status != 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "status 只能为 0 或 1");
        }
        userApiKeyRepository.updateStatus(id, status);
        return userApiKeyRepository.findById(id);
    }

    /** 管理端重置 Key 密钥：旧密钥立即失效，返回新明文一次。 */
    public Map<String, Object> resetAdmin(long id) {
        Map<String, Object> row = userApiKeyRepository.findById(id);
        if (row == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "Key 不存在");
        }
        String raw = generateRawKey();
        userApiKeyRepository.resetSecret(id, prefixOf(raw), UserApiKeyRepository.hashKey(raw));
        Map<String, Object> out = new HashMap<String, Object>(userApiKeyRepository.findById(id));
        out.put("apiKey", raw);
        return out;
    }

    /** 管理端删除 Key：历史调用流水保留 apiKeyId，Key 本身不可再鉴权。 */
    public Map<String, Object> deleteAdmin(long id) {
        Map<String, Object> row = userApiKeyRepository.findById(id);
        if (row == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "Key 不存在");
        }
        userApiKeyRepository.deleteById(id);
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        out.put("id", id);
        out.put("userId", row.get("userId"));
        return out;
    }

    public Map<String, Object> whoami(long userId, long keyId, String keyPrefix) {
        Map<String, Object> m = new HashMap<>();
        m.put("userId", userId);
        m.put("keyId", keyId);
        m.put("keyPrefix", keyPrefix);
        return m;
    }

    private void attachUsage(List<Map<String, Object>> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        Map<Long, Map<String, Object>> usages = loadUsage(idsOf(rows));
        for (Map<String, Object> row : rows) {
            long id = asLong(row.get("id"));
            Map<String, Object> usage = usages.get(id);
            if (usage == null) {
                usage = BillClient.zeroKeyUsage();
            }
            row.put("usage", usage);
            row.put("usageState", usageStateOf(usage));
        }
    }

    private Map<Long, Map<String, Object>> loadUsage(Collection<Long> keyIds) {
        Map<Long, Map<String, Object>> out = new HashMap<>();
        if (keyIds == null || keyIds.isEmpty()) {
            return out;
        }
        Map<Long, Map<String, Object>> summaries = billClient.keyUsageSummaries(keyIds);
        for (Long keyId : keyIds) {
            Map<String, Object> usage = summaries == null ? null : summaries.get(keyId);
            out.put(keyId, usage == null ? BillClient.zeroKeyUsage() : usage);
        }
        return out;
    }

    private static Set<Long> idsOf(List<Map<String, Object>> rows) {
        Set<Long> ids = new HashSet<>();
        for (Map<String, Object> row : rows) {
            ids.add(asLong(row.get("id")));
        }
        return ids;
    }

    private static String usageStateOf(Map<String, Object> usage) {
        return asLong(usage.get("calls")) > 0 ? "USED" : "NEVER";
    }

    private static String normalizeSort(String sort) {
        if (!StringUtils.hasText(sort)) {
            return "createdAt";
        }
        String s = sort.trim();
        if ("createdAt".equalsIgnoreCase(s)) {
            return "createdAt";
        }
        if ("calls".equalsIgnoreCase(s)) {
            return "calls";
        }
        if ("lastUsedAt".equalsIgnoreCase(s)) {
            return "lastUsedAt";
        }
        if ("userAmount".equalsIgnoreCase(s)) {
            return "userAmount";
        }
        throw new BusinessException(ResultCode.PARAM_ERROR, "sort 只支持 createdAt/calls/lastUsedAt/userAmount");
    }

    private static boolean normalizeAsc(String order) {
        if (!StringUtils.hasText(order)) {
            return false;
        }
        String o = order.trim();
        if ("asc".equalsIgnoreCase(o)) {
            return true;
        }
        if ("desc".equalsIgnoreCase(o)) {
            return false;
        }
        throw new BusinessException(ResultCode.PARAM_ERROR, "order 只能为 asc 或 desc");
    }

    private static String normalizeUsageState(String usageState) {
        if (!StringUtils.hasText(usageState)) {
            return null;
        }
        String s = usageState.trim().toUpperCase(Locale.ROOT);
        if ("USED".equals(s) || "NEVER".equals(s)) {
            return s;
        }
        throw new BusinessException(ResultCode.PARAM_ERROR, "usageState 只能为 USED 或 NEVER");
    }

    private static Comparator<KeyRow> comparatorOf(String sortKey, boolean asc) {
        Comparator<KeyRow> cmp;
        if ("calls".equals(sortKey)) {
            cmp = Comparator.comparingLong((KeyRow r) -> r.calls);
            if (!asc) {
                cmp = cmp.reversed();
            }
        } else if ("userAmount".equals(sortKey)) {
            cmp = Comparator.comparingLong((KeyRow r) -> r.userAmount);
            if (!asc) {
                cmp = cmp.reversed();
            }
        } else if ("lastUsedAt".equals(sortKey)) {
            // 从未使用（null）始终排在最后，不随升降序变化
            Comparator<String> nonNull = asc ? Comparator.naturalOrder() : Comparator.reverseOrder();
            cmp = Comparator.comparing((KeyRow r) -> r.lastUsedAt, Comparator.nullsLast(nonNull));
        } else {
            cmp = Comparator.comparing((KeyRow r) -> r.createdAt);
            if (!asc) {
                cmp = cmp.reversed();
            }
        }
        return cmp.thenComparing((KeyRow a, KeyRow b) -> Long.compare(b.id, a.id));
    }

    private static Map<String, Object> queryResult(List<Map<String, Object>> items,
                                                   int total,
                                                   int page,
                                                   int pageSize,
                                                   int all,
                                                   int enabled,
                                                   int disabled,
                                                   int used,
                                                   int neverUsed) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", total);
        out.put("page", page);
        out.put("pageSize", pageSize);
        Map<String, Object> counts = new LinkedHashMap<>();
        counts.put("all", all);
        counts.put("enabled", enabled);
        counts.put("disabled", disabled);
        counts.put("used", used);
        counts.put("neverUsed", neverUsed);
        out.put("counts", counts);
        return out;
    }

    private static String trimToNull(String v) {
        return StringUtils.hasText(v) ? v.trim() : null;
    }

    private static long asLong(Object v) {
        if (v instanceof Number) {
            return ((Number) v).longValue();
        }
        if (v == null) {
            return 0L;
        }
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }

    private Map<String, Object> requireOwned(long id, long userId) {
        Map<String, Object> row = userApiKeyRepository.findById(id);
        if (row == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "Key 不存在");
        }
        if (((Number) row.get("userId")).longValue() != userId) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权操作该 Key");
        }
        return row;
    }

    private static void requireTitle(String title) {
        if (!StringUtils.hasText(title)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "标题不能为空");
        }
        if (title.trim().length() > 64) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "标题过长");
        }
    }

    private static String emptyToNull(String v) {
        return StringUtils.hasText(v) ? v.trim() : null;
    }

    private static String generateRawKey() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return "zs-" + HexFormat.of().formatHex(bytes);
    }

    private static String prefixOf(String raw) {
        // zs- + 8 hex ≈ 11 chars for list display
        return raw.length() <= 11 ? raw : raw.substring(0, 11);
    }

    /** 管理端 Key 列表项；仅包含契约字段，不含 key_hash / 上游成本。 */
    private static final class KeyRow {
        final long id;
        final long userId;
        final String nickname;
        final String title;
        final String remark;
        final String keyPrefix;
        final int status;
        final LocalDateTime createdAt;
        final LocalDateTime updatedAt;
        final Map<String, Object> usage;
        final String usageState;
        final long calls;
        final long userAmount;
        final String lastUsedAt;

        private KeyRow(long id,
                       long userId,
                       String nickname,
                       String title,
                       String remark,
                       String keyPrefix,
                       int status,
                       LocalDateTime createdAt,
                       LocalDateTime updatedAt,
                       Map<String, Object> usage,
                       String usageState,
                       long calls,
                       long userAmount,
                       String lastUsedAt) {
            this.id = id;
            this.userId = userId;
            this.nickname = nickname;
            this.title = title;
            this.remark = remark;
            this.keyPrefix = keyPrefix;
            this.status = status;
            this.createdAt = createdAt;
            this.updatedAt = updatedAt;
            this.usage = usage;
            this.usageState = usageState;
            this.calls = calls;
            this.userAmount = userAmount;
            this.lastUsedAt = lastUsedAt;
        }

        static KeyRow of(Map<String, Object> row, Map<String, Object> usage, Map<Long, String> names) {
            long uid = asLong(row.get("userId"));
            String name = names.get(uid);
            String lastUsedAt = usage.get("lastUsedAt") == null ? null : String.valueOf(usage.get("lastUsedAt"));
            return new KeyRow(
                    asLong(row.get("id")),
                    uid,
                    StringUtils.hasText(name) ? name : ("用户" + uid),
                    row.get("title") == null ? null : String.valueOf(row.get("title")),
                    row.get("remark") == null ? null : String.valueOf(row.get("remark")),
                    row.get("keyPrefix") == null ? null : String.valueOf(row.get("keyPrefix")),
                    row.get("status") instanceof Number ? ((Number) row.get("status")).intValue() : 0,
                    (LocalDateTime) row.get("createdAt"),
                    (LocalDateTime) row.get("updatedAt"),
                    usage,
                    usageStateOf(usage),
                    asLong(usage.get("calls")),
                    asLong(usage.get("userAmount")),
                    lastUsedAt
            );
        }

        Map<String, Object> toItem() {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", id);
            item.put("userId", userId);
            item.put("nickname", nickname);
            item.put("title", title);
            item.put("remark", remark);
            item.put("keyPrefix", keyPrefix);
            item.put("status", status);
            item.put("createdAt", createdAt);
            item.put("updatedAt", updatedAt);
            item.put("usage", usage);
            item.put("usageState", usageState);
            return item;
        }
    }
}
