package com.zhishuan.bill.security;

import com.zhishuan.bill.repo.UserAuthRepository;
import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@Component
public class AdminAuthInterceptor implements HandlerInterceptor {

    private final JwtService jwtService;
    private final UserAuthRepository userAuthRepository;

    public AdminAuthInterceptor(JwtService jwtService, UserAuthRepository userAuthRepository) {
        this.jwtService = jwtService;
        this.userAuthRepository = userAuthRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String header = request.getHeader("Authorization");
        if (!StringUtils.hasText(header) || !header.startsWith("Bearer ")) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        String token = header.substring(7).trim();
        if (!StringUtils.hasText(token)) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        long userId = jwtService.userIdFromToken(token);
        Integer status = userAuthRepository.findUserStatus(userId);
        if (status == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        if (status != 1) {
            throw new BusinessException(ResultCode.USER_DISABLED);
        }
        if (!userAuthRepository.hasAdminRole(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "非管理端用户");
        }
        request.setAttribute(AdminPrincipal.REQUEST_ATTR,
                new AdminPrincipal(userId, userAuthRepository.findPhone(userId)));
        return true;
    }
}
