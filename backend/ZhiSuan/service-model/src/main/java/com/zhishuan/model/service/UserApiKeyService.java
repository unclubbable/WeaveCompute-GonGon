package com.zhishuan.model.service;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.model.repo.UserApiKeyRepository;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

@Service
public class UserApiKeyService {

    private static final int MAX_KEYS_PER_USER = 20;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserApiKeyRepository userApiKeyRepository;

    public UserApiKeyService(UserApiKeyRepository userApiKeyRepository) {
        this.userApiKeyRepository = userApiKeyRepository;
    }

    public List<Map<String, Object>> listMine(long userId) {
        return userApiKeyRepository.listByUser(userId);
    }

    public List<Map<String, Object>> listAdmin(Long userId, Integer status, Integer limit) {
        int lim = limit == null ? 50 : limit;
        return userApiKeyRepository.listAdmin(userId, status, lim);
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

    public Map<String, Object> whoami(long userId, long keyId, String keyPrefix) {
        Map<String, Object> m = new HashMap<>();
        m.put("userId", userId);
        m.put("keyId", keyId);
        m.put("keyPrefix", keyPrefix);
        return m;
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
}
