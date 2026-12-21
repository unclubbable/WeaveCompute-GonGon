package com.zhishuan.model.security;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.model.repo.UserAdminRepository;
import com.zhishuan.model.repo.UserApiKeyRepository;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.Map;

@Component
public class ApiKeyAuthInterceptor implements HandlerInterceptor {

    private final UserApiKeyRepository userApiKeyRepository;
    private final UserAdminRepository userAdminRepository;

    public ApiKeyAuthInterceptor(UserApiKeyRepository userApiKeyRepository,
                                 UserAdminRepository userAdminRepository) {
        this.userApiKeyRepository = userApiKeyRepository;
        this.userAdminRepository = userAdminRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String header = request.getHeader("Authorization");
        if (!StringUtils.hasText(header) || !header.startsWith("Bearer ")) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        String raw = header.substring(7).trim();
        if (!StringUtils.hasText(raw) || !raw.startsWith("zs-")) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "请使用统一 Key（zs- 开头）");
        }

        String hash = UserApiKeyRepository.hashKey(raw);
        Map<String, Object> row = userApiKeyRepository.findByHash(hash);
        if (row == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "Key 无效");
        }
        if (((Number) row.get("status")).intValue() != 1) {
            throw new BusinessException(ResultCode.FORBIDDEN, "Key 已禁用");
        }

        long userId = ((Number) row.get("userId")).longValue();
        Integer userStatus = userAdminRepository.findUserStatus(userId);
        if (userStatus == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        if (userStatus != 1) {
            throw new BusinessException(ResultCode.USER_DISABLED);
        }

        long keyId = ((Number) row.get("id")).longValue();
        String prefix = (String) row.get("keyPrefix");
        request.setAttribute(ApiKeyPrincipal.REQUEST_ATTR, new ApiKeyPrincipal(userId, keyId, prefix));
        return true;
    }
}
