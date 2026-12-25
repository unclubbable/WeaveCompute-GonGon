package com.zhishuan.model.security;

import com.zhishuan.common.security.AdminAccountLookup;
import com.zhishuan.common.security.JwtService;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

/**
 * WebSocket 握手：从 query {@code token} 取用户 JWT，校验后把 userId 写入 attributes。
 */
@Component
public class ChatWsHandshakeInterceptor implements HandshakeInterceptor {

    public static final String ATTR_USER_ID = "chatUserId";

    private final JwtService jwtService;
    private final AdminAccountLookup accountLookup;

    public ChatWsHandshakeInterceptor(JwtService jwtService, AdminAccountLookup accountLookup) {
        this.jwtService = jwtService;
        this.accountLookup = accountLookup;
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        if (!(request instanceof ServletServerHttpRequest)) {
            return false;
        }
        String token = ((ServletServerHttpRequest) request).getServletRequest().getParameter("token");
        if (!StringUtils.hasText(token) || token.startsWith("zs-")) {
            return false;
        }
        try {
            long userId = jwtService.userIdFromToken(token.trim());
            Integer status = accountLookup.findUserStatus(userId);
            if (status == null || status != 1) {
                return false;
            }
            attributes.put(ATTR_USER_ID, userId);
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
        // no-op
    }
}
