package com.zhishuan.model.security;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.common.security.AdminPrincipal;
import com.zhishuan.common.security.RequirePermChecker;
import com.zhishuan.model.repo.UserAdminRepository;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.List;

@Component
public class AdminAuthInterceptor implements HandlerInterceptor {

    private final JwtService jwtService;
    private final UserAdminRepository userAdminRepository;

    public AdminAuthInterceptor(JwtService jwtService, UserAdminRepository userAdminRepository) {
        this.jwtService = jwtService;
        this.userAdminRepository = userAdminRepository;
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
        Integer status = userAdminRepository.findUserStatus(userId);
        if (status == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        if (status != 1) {
            throw new BusinessException(ResultCode.USER_DISABLED);
        }
        if (!userAdminRepository.hasAdminRole(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "非管理端用户");
        }

        List<String> roles = userAdminRepository.listRoleCodes(userId);
        List<String> perms = userAdminRepository.listPermCodes(userId);
        String phone = userAdminRepository.findPhone(userId);
        AdminPrincipal principal = new AdminPrincipal(userId, phone, null, roles, perms);
        request.setAttribute(AdminPrincipal.REQUEST_ATTR, principal);

        // 注解优先；无注解则按路径映射
        if (handler instanceof HandlerMethod
                && (((HandlerMethod) handler).getMethodAnnotation(com.zhishuan.common.security.RequirePerm.class) != null
                || ((HandlerMethod) handler).getBeanType().getAnnotation(com.zhishuan.common.security.RequirePerm.class) != null)) {
            RequirePermChecker.checkAnnotation(request, handler, principal);
        } else {
            String uri = request.getRequestURI();
            String menu = AdminPathPerm.menuOf(uri);
            String writeBtn = AdminPathPerm.writeBtnOf(uri);
            boolean okMenu = principal.hasPerm(menu)
                    || principal.hasPerm("menu:model");
            if (!okMenu) {
                throw new BusinessException(ResultCode.FORBIDDEN, "无菜单权限");
            }
            if (RequirePermChecker.isWrite(request.getMethod()) && StringUtils.hasText(writeBtn)
                    && !principal.hasPerm(writeBtn)) {
                throw new BusinessException(ResultCode.FORBIDDEN, "无操作权限");
            }
        }
        return true;
    }
}
