package com.zhishuan.user.security;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.common.security.AdminPrincipal;
import com.zhishuan.common.security.RequirePermChecker;
import com.zhishuan.user.domain.UserRow;
import com.zhishuan.user.repo.RoleRepository;
import com.zhishuan.user.repo.UserRepository;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.List;

@Component
public class AdminAuthInterceptor implements HandlerInterceptor {

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;

    public AdminAuthInterceptor(JwtService jwtService,
                                UserRepository userRepository,
                                RoleRepository roleRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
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
        UserRow user = userRepository.findById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException(ResultCode.USER_DISABLED);
        }
        if (!roleRepository.hasAdminRole(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "非管理端用户");
        }

        List<String> roles = roleRepository.listRoleCodes(userId);
        List<String> perms = roleRepository.listPermCodes(userId);
        AdminPrincipal principal = new AdminPrincipal(
                userId, user.getPhone(), user.getNickname(), roles, perms
        );
        request.setAttribute(AdminPrincipal.REQUEST_ATTR, principal);
        RequirePermChecker.checkAnnotation(request, handler, principal);
        return true;
    }
}
