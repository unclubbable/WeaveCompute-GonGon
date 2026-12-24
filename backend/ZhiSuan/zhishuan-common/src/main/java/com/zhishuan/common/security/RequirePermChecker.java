package com.zhishuan.common.security;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import org.springframework.util.StringUtils;
import org.springframework.web.method.HandlerMethod;

import javax.servlet.http.HttpServletRequest;

/**
 * 根据 {@link RequirePerm} 校验当前管理员权限。无注解则跳过（由路径规则等其它层处理）。
 */
public final class RequirePermChecker {

    private RequirePermChecker() {
    }

    public static void checkAnnotation(HttpServletRequest request, Object handler, AdminPrincipal principal) {
        if (!(handler instanceof HandlerMethod)) {
            return;
        }
        HandlerMethod hm = (HandlerMethod) handler;
        RequirePerm ann = hm.getMethodAnnotation(RequirePerm.class);
        if (ann == null) {
            ann = hm.getBeanType().getAnnotation(RequirePerm.class);
        }
        if (ann == null) {
            return;
        }
        require(principal, ann.value(), ann.writeBtn(), request.getMethod());
    }

    public static void require(AdminPrincipal principal, String[] menus, String writeBtn, String httpMethod) {
        if (principal == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        if (menus != null && menus.length > 0 && !principal.hasAnyPerm(menus)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无菜单权限");
        }
        if (isWrite(httpMethod) && StringUtils.hasText(writeBtn) && !principal.hasPerm(writeBtn)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无操作权限");
        }
    }

    public static boolean isWrite(String method) {
        if (method == null) {
            return false;
        }
        String m = method.toUpperCase();
        return "POST".equals(m) || "PUT".equals(m) || "DELETE".equals(m) || "PATCH".equals(m);
    }
}
