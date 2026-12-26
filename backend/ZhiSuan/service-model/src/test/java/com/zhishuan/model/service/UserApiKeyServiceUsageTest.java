package com.zhishuan.model.service;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.model.client.BillClient;
import com.zhishuan.model.repo.UserAdminRepository;
import com.zhishuan.model.repo.UserApiKeyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserApiKeyServiceUsageTest {

    private static final Set<String> USAGE_FIELDS = new HashSet<>(Arrays.asList(
            "calls", "promptTokens", "completionTokens", "totalTokens", "userAmount", "lastUsedAt"));
    private static final List<String> ITEM_FIELDS = Arrays.asList(
            "id", "userId", "nickname", "title", "remark", "keyPrefix", "status",
            "createdAt", "updatedAt", "usage", "usageState");

    private UserApiKeyRepository repository;
    private UserAdminRepository userAdminRepository;
    private BillClient billClient;
    private UserApiKeyService service;
    private List<Map<String, Object>> rows;

    @BeforeEach
    void setUp() {
        repository = mock(UserApiKeyRepository.class);
        userAdminRepository = mock(UserAdminRepository.class);
        billClient = mock(BillClient.class);
        service = new UserApiKeyService(repository, userAdminRepository, billClient);

        rows = new ArrayList<>();
        rows.add(keyRow(1L, 1L, 1, "默认 Key", "常用", "zs-aaaa1111", 0));
        rows.add(keyRow(2L, 1L, 1, "备用 Key", null, "zs-bbbb2222", 1));
        rows.add(keyRow(3L, 1L, 1, "生产 Key", "服务调用", "zs-cccc3333", 2));
        rows.add(keyRow(4L, 1L, 0, "旧 Key", "已停用", "zs-dddd4444", 3));
        rows.add(keyRow(5L, 1L, 0, "停用 Key", null, "zs-eeee5555", 4));

        when(repository.listForQuery(isNull(), isNull(), isNull())).thenReturn(rows);
        when(billClient.keyUsageSummaries(anyCollection())).thenReturn(usageFixture());
        when(userAdminRepository.mapDisplayNames(anyCollection()))
                .thenReturn(Collections.singletonMap(1L, "用户端"));
    }

    @Test
    void listMineAddsUsageStateAndZeroUsageForNeverUsedKeys() {
        List<Map<String, Object>> mine = new ArrayList<>(rows.subList(0, 2));
        when(repository.listByUser(1L)).thenReturn(mine);

        List<Map<String, Object>> out = service.listMine(1L);

        assertEquals(2, out.size());
        Map<String, Object> used = out.get(0);
        Map<String, Object> never = out.get(1);
        assertEquals("USED", used.get("usageState"));
        assertEquals("NEVER", never.get("usageState"));

        Map<?, ?> usedUsage = (Map<?, ?>) used.get("usage");
        assertEquals(USAGE_FIELDS, new HashSet<>(usedUsage.keySet()));
        assertEquals(5L, usedUsage.get("calls"));
        assertEquals(100L, usedUsage.get("promptTokens"));
        assertEquals(50L, usedUsage.get("completionTokens"));
        assertEquals(150L, usedUsage.get("totalTokens"));
        assertEquals(500L, usedUsage.get("userAmount"));
        assertEquals("2026-12-25 10:00:00", usedUsage.get("lastUsedAt"));

        Map<?, ?> neverUsage = (Map<?, ?>) never.get("usage");
        assertEquals(USAGE_FIELDS, new HashSet<>(neverUsage.keySet()));
        assertEquals(0L, neverUsage.get("calls"));
        assertEquals(0L, neverUsage.get("promptTokens"));
        assertEquals(0L, neverUsage.get("completionTokens"));
        assertEquals(0L, neverUsage.get("totalTokens"));
        assertEquals(0L, neverUsage.get("userAmount"));
        assertNull(neverUsage.get("lastUsedAt"));

        // 原字段保留，只新增 usage / usageState
        assertEquals("默认 Key", used.get("title"));
        assertEquals("zs-aaaa1111", used.get("keyPrefix"));
        assertTrue(used.containsKey("remark") && used.containsKey("createdAt") && used.containsKey("updatedAt"));
        assertFalse(String.valueOf(out).contains("upstream"));
        assertFalse(String.valueOf(out).contains("feeAmount"));
        assertFalse(String.valueOf(out).contains("cost"));

        ArgumentCaptor<Collection<Long>> captor = collectionCaptor();
        verify(billClient).keyUsageSummaries(captor.capture());
        assertEquals(new HashSet<>(Arrays.asList(1L, 2L)), new HashSet<>(captor.getValue()));
    }

    @Test
    void queryAdminDefaultsSortsByCreatedAtDescAndCountsIndependently() {
        Map<String, Object> out = service.queryAdmin(null, null, null, null, null, null, null, null, null);

        assertEquals(5, out.get("total"));
        assertEquals(1, out.get("page"));
        assertEquals(20, out.get("pageSize"));
        assertEquals(Arrays.asList(5L, 4L, 3L, 2L, 1L), ids(out));
        assertCounts(out, 5, 3, 2, 3, 2);

        Map<?, ?> first = (Map<?, ?>) ((List<?>) out.get("items")).get(0);
        assertEquals(new ArrayList<>(ITEM_FIELDS), new ArrayList<>(first.keySet()));
        assertEquals("用户端", first.get("nickname"));
        assertEquals("NEVER", first.get("usageState"));
        assertEquals(USAGE_FIELDS, new HashSet<>(((Map<?, ?>) first.get("usage")).keySet()));
        assertEquals(0L, ((Map<?, ?>) first.get("usage")).get("calls"));
        assertNull(((Map<?, ?>) first.get("usage")).get("lastUsedAt"));
        assertFalse(String.valueOf(out).contains("upstream"));
        assertFalse(String.valueOf(out).contains("feeAmount"));
        assertFalse(String.valueOf(out).contains("keyHash"));

        ArgumentCaptor<Collection<Long>> captor = collectionCaptor();
        verify(billClient).keyUsageSummaries(captor.capture());
        assertEquals(new HashSet<>(Arrays.asList(1L, 2L, 3L, 4L, 5L)), new HashSet<>(captor.getValue()));
    }

    @Test
    void queryAdminAppliesStatusAndUsageStateButCountsIgnoreOneConditionEach() {
        Map<String, Object> out = service.queryAdmin(null, null, 1, "USED", null, "calls", "desc", 1, 2);

        assertEquals(2, out.get("total"));
        assertEquals(1, out.get("page"));
        assertEquals(2, out.get("pageSize"));
        assertEquals(Arrays.asList(1L, 3L), ids(out));
        assertCounts(out, 3, 2, 1, 2, 1);

        Map<String, Object> usedOnly = service.queryAdmin(null, null, null, "never", null, null, null, null, null);
        assertEquals(Arrays.asList(5L, 2L), ids(usedOnly));
        assertEquals(2, usedOnly.get("total"));
        assertCounts(usedOnly, 2, 1, 1, 3, 2);

        Map<String, Object> disabledOnly = service.queryAdmin(null, null, 0, null, null, null, null, null, null);
        assertEquals(Arrays.asList(5L, 4L), ids(disabledOnly));
        assertEquals(2, disabledOnly.get("total"));
        assertCounts(disabledOnly, 5, 3, 2, 1, 1);
    }

    @Test
    void queryAdminSupportsAllSortKeysAndOrder() {
        assertEquals(Arrays.asList(1L, 2L, 3L, 4L, 5L),
                ids(service.queryAdmin(null, null, null, null, null, "createdAt", "asc", 1, 100)));
        assertEquals(Arrays.asList(5L, 2L, 4L, 3L, 1L),
                ids(service.queryAdmin(null, null, null, null, null, "calls", "asc", 1, 100)));
        assertEquals(Arrays.asList(1L, 3L, 5L, 4L, 2L),
                ids(service.queryAdmin(null, null, null, null, null, "userAmount", "desc", 1, 100)));
        // 从未使用（lastUsedAt=null）始终排最后：降序最新在前，升序最旧在前
        assertEquals(Arrays.asList(1L, 3L, 4L, 5L, 2L),
                ids(service.queryAdmin(null, null, null, null, null, "lastUsedAt", "desc", 1, 100)));
        assertEquals(Arrays.asList(4L, 3L, 1L, 5L, 2L),
                ids(service.queryAdmin(null, null, null, null, null, "lastUsedAt", "asc", 1, 100)));
    }

    @Test
    void queryAdminPaginatesOnServerAndClampsPageSize() {
        Map<String, Object> secondPage = service.queryAdmin(null, null, null, null, null, null, null, 2, 2);
        assertEquals(5, secondPage.get("total"));
        assertEquals(2, secondPage.get("page"));
        assertEquals(2, secondPage.get("pageSize"));
        assertEquals(Arrays.asList(3L, 2L), ids(secondPage));

        Map<String, Object> beyond = service.queryAdmin(null, null, null, null, null, null, null, 99, 2);
        assertEquals(5, beyond.get("total"));
        assertTrue(((List<?>) beyond.get("items")).isEmpty());

        Map<String, Object> clamped = service.queryAdmin(null, null, null, null, null, null, null, 0, 500);
        assertEquals(1, clamped.get("page"));
        assertEquals(100, clamped.get("pageSize"));
    }

    @Test
    void queryAdminUserQWithoutMatchedUsersReturnsEmptyWithoutCallingBill() {
        when(userAdminRepository.searchUserIds("无此人")).thenReturn(Collections.emptyList());

        Map<String, Object> out = service.queryAdmin(null, "无此人", null, null, "任意", null, null, 1, 20);

        assertEquals(0, out.get("total"));
        assertTrue(((List<?>) out.get("items")).isEmpty());
        assertCounts(out, 0, 0, 0, 0, 0);
        verify(repository, never()).listForQuery(any(), any(), any());
        verify(billClient, never()).keyUsageSummaries(anyCollection());
    }

    @Test
    void queryAdminPassesUserKeywordMatchesAndKeyKeywordToRepository() {
        List<Long> matchedUsers = Arrays.asList(1L, 2L);
        when(userAdminRepository.searchUserIds("用户")).thenReturn(matchedUsers);
        Map<String, Object> onlyProduction = rows.get(2);
        when(repository.listForQuery(isNull(), eq(matchedUsers), eq("生产")))
                .thenReturn(Collections.singletonList(onlyProduction));

        Map<String, Object> out = service.queryAdmin(null, " 用户 ", null, null, " 生产 ", null, null, null, null);

        assertEquals(1, out.get("total"));
        assertEquals(Collections.singletonList(3L), ids(out));
        assertCounts(out, 1, 1, 0, 1, 0);
        verify(repository).listForQuery(isNull(), eq(matchedUsers), eq("生产"));
        ArgumentCaptor<Collection<Long>> captor = collectionCaptor();
        verify(billClient).keyUsageSummaries(captor.capture());
        assertEquals(new HashSet<>(Collections.singletonList(3L)), new HashSet<>(captor.getValue()));
    }

    @Test
    void queryAdminRejectsInvalidEnumAndNumericFilters() {
        assertParamError(() -> service.queryAdmin(null, null, null, "SOMETIMES", null, null, null, null, null));
        assertParamError(() -> service.queryAdmin(null, null, null, null, null, "id", null, null, null));
        assertParamError(() -> service.queryAdmin(null, null, null, null, null, null, "up", null, null));
        assertParamError(() -> service.queryAdmin(null, null, 2, null, null, null, null, null, null));
    }

    @Test
    void keyOptionsReturnsOnlyPickerFieldsAndClampsLimit() {
        when(userAdminRepository.mapDisplayNames(anyCollection()))
                .thenReturn(Collections.singletonMap(1L, "用户端"));
        when(repository.listOptions(eq(1L), eq("step"), eq(100)))
                .thenReturn(rows.subList(0, 2));

        List<Map<String, Object>> options = service.keyOptions(" step ", 1L, 500);

        verify(repository).listOptions(1L, "step", 100);
        assertEquals(2, options.size());
        Map<String, Object> first = options.get(0);
        assertEquals(Arrays.asList("id", "userId", "title", "keyPrefix", "status", "nickname"),
                new ArrayList<>(first.keySet()));
        assertEquals(1L, first.get("id"));
        assertEquals(1L, first.get("userId"));
        assertEquals("默认 Key", first.get("title"));
        assertEquals("zs-aaaa1111", first.get("keyPrefix"));
        assertEquals(1, first.get("status"));
        assertEquals("用户端", first.get("nickname"));
        assertFalse(first.containsKey("remark"));
        assertFalse(first.containsKey("keyHash"));

        service.keyOptions(null, null, null);
        verify(repository).listOptions(isNull(), isNull(), eq(50));
        service.keyOptions(null, null, 5);
        verify(repository).listOptions(isNull(), isNull(), eq(5));
    }

    @Test
    void legacyAdminListStillAddsNicknameWithoutUsage() {
        when(repository.listAdmin(null, null, 50)).thenReturn(new ArrayList<>(rows.subList(0, 1)));

        List<Map<String, Object>> out = service.listAdmin(null, null, null);

        assertEquals(1, out.size());
        assertEquals("用户端", out.get(0).get("nickname"));
        assertFalse(out.get(0).containsKey("usage"));
        assertFalse(out.get(0).containsKey("usageState"));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static ArgumentCaptor<Collection<Long>> collectionCaptor() {
        return (ArgumentCaptor) ArgumentCaptor.forClass(Collection.class);
    }

    private static Map<String, Object> keyRow(long id, long userId, int status, String title, String remark,
                                              String prefix, int createdMinute) {
        Map<String, Object> row = new HashMap<>();
        row.put("id", id);
        row.put("userId", userId);
        row.put("title", title);
        row.put("remark", remark);
        row.put("keyPrefix", prefix);
        row.put("status", status);
        LocalDateTime created = LocalDateTime.of(2026, 12, 21, 10, 0, 0).plusMinutes(createdMinute);
        row.put("createdAt", created);
        row.put("updatedAt", created.plusMinutes(1));
        return row;
    }

    private static Map<String, Object> usage(long calls, long promptTokens, long completionTokens,
                                             long userAmount, String lastUsedAt) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("calls", calls);
        m.put("promptTokens", promptTokens);
        m.put("completionTokens", completionTokens);
        m.put("totalTokens", promptTokens + completionTokens);
        m.put("userAmount", userAmount);
        m.put("lastUsedAt", lastUsedAt);
        return m;
    }

    private static Map<Long, Map<String, Object>> usageFixture() {
        Map<Long, Map<String, Object>> out = new HashMap<>();
        out.put(1L, usage(5, 100, 50, 500, "2026-12-25 10:00:00"));
        out.put(3L, usage(2, 10, 20, 30, "2026-12-24 09:00:00"));
        out.put(4L, usage(1, 5, 5, 0, "2026-12-23 09:00:00"));
        return out;
    }

    @SuppressWarnings("unchecked")
    private static List<Long> ids(Map<String, Object> result) {
        List<Long> ids = new ArrayList<>();
        for (Object item : (List<?>) result.get("items")) {
            ids.add(((Number) ((Map<String, Object>) item).get("id")).longValue());
        }
        return ids;
    }

    private static void assertCounts(Map<String, Object> result, int all, int enabled, int disabled,
                                     int used, int neverUsed) {
        Map<?, ?> counts = (Map<?, ?>) result.get("counts");
        assertEquals(all, ((Number) counts.get("all")).intValue());
        assertEquals(enabled, ((Number) counts.get("enabled")).intValue());
        assertEquals(disabled, ((Number) counts.get("disabled")).intValue());
        assertEquals(used, ((Number) counts.get("used")).intValue());
        assertEquals(neverUsed, ((Number) counts.get("neverUsed")).intValue());
    }

    private static void assertParamError(Runnable runnable) {
        BusinessException ex = assertThrows(BusinessException.class, runnable::run);
        assertEquals(ResultCode.PARAM_ERROR.getCode(), ex.getCode());
    }
}
