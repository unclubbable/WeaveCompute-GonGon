package com.zhishuan.common.security;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.util.StringUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.List;

/**
 * 管理端 JWT + 角色 + 权限码。路径菜单兜底由可选 {@link AdminPathPermSupport} 提供。
 */
public class AdminAuthInterceptor implements HandlerInterceptor {

    private final JwtService jwtService;
    private final AdminAccountLookup accountLookup;
    private final ObjectProvider<AdminPathPermSupport> pathPermSupport;

    public AdminAuthInterceptor(JwtService jwtService,
                                AdminAccountLookup accountLookup,
                                ObjectProvider<AdminPathPermSupport> pathPermSupport) {
        this.jwtService = jwtService;
        this.accountLookup = accountLookup;
        this.pathPermSupport = pathPermSupport;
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
        Integer status = accountLookup.findUserStatus(userId);
        if (status == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        if (status != 1) {
            throw new BusinessException(ResultCode.USER_DISABLED);
        }
        if (!accountLookup.hasAdminRole(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "非管理端用户");
        }

        List<String> roles = accountLookup.listRoleCodes(userId);
        List<String> perms = accountLookup.listPermCodes(userId);
        AdminPrincipal principal = new AdminPrincipal(
                userId, accountLookup.findPhone(userId), null, roles, perms
        );
        request.setAttribute(AdminPrincipal.REQUEST_ATTR, principal);

        boolean hasAnn = handler instanceof HandlerMethod
                && (((HandlerMethod) handler).getMethodAnnotation(RequirePerm.class) != null
                || ((HandlerMethod) handler).getBeanType().getAnnotation(RequirePerm.class) != null);
        if (hasAnn) {
            RequirePermChecker.checkAnnotation(request, handler, principal);
            return true;
        }

        AdminPathPermSupport path = pathPermSupport.getIfAvailable();
        if (path == null) {
            return true;
        }
        String uri = request.getRequestURI();
        String menu = path.menuOf(uri);
        if (!path.allowMenu(principal, menu)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无菜单权限");
        }
        String writeBtn = path.writeBtnOf(uri);
        if (RequirePermChecker.isWrite(request.getMethod()) && StringUtils.hasText(writeBtn)
                && !principal.hasPerm(writeBtn)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无操作权限");
        }
        return true;
    }
}
