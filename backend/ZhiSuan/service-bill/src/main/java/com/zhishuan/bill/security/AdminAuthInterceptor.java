package com.zhishuan.bill.security;

import com.zhishuan.bill.repo.UserAuthRepository;
import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.common.security.AdminPrincipal;
import com.zhishuan.common.security.RequirePermChecker;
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

        List<String> roles = userAuthRepository.listRoleCodes(userId);
        List<String> perms = userAuthRepository.listPermCodes(userId);
        AdminPrincipal principal = new AdminPrincipal(
                userId, userAuthRepository.findPhone(userId), null, roles, perms
        );
        request.setAttribute(AdminPrincipal.REQUEST_ATTR, principal);

        if (handler instanceof HandlerMethod
                && (((HandlerMethod) handler).getMethodAnnotation(com.zhishuan.common.security.RequirePerm.class) != null
                || ((HandlerMethod) handler).getBeanType().getAnnotation(com.zhishuan.common.security.RequirePerm.class) != null)) {
            RequirePermChecker.checkAnnotation(request, handler, principal);
        } else {
            String uri = request.getRequestURI();
            String menu = billMenuOf(uri);
            if (!principal.hasPerm(menu) && !principal.hasPerm("menu:bill")
                    && !(menu.equals("menu:model:usage") && principal.hasPerm("menu:model"))) {
                throw new BusinessException(ResultCode.FORBIDDEN, "无菜单权限");
            }
        }
        return true;
    }

    private static String billMenuOf(String uri) {
        if (uri != null && uri.contains("/usage")) {
            return "menu:model:usage";
        }
        return "menu:bill";
    }
}
