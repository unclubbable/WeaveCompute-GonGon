package com.zhishuan.bill.security;

import com.zhishuan.bill.config.InternalProperties;
import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@Component
public class InternalAuthInterceptor implements HandlerInterceptor {

    public static final String HEADER = "X-Zhishuan-Internal-Token";

    private final InternalProperties internalProperties;

    public InternalAuthInterceptor(InternalProperties internalProperties) {
        this.internalProperties = internalProperties;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String token = request.getHeader(HEADER);
        String expect = internalProperties.getToken();
        if (!StringUtils.hasText(expect) || "CHANGE_ME".equals(expect)
                || !StringUtils.hasText(token) || !expect.equals(token)) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "内部调用凭证无效");
        }
        return true;
    }
}
