package com.zhishuan.model.config;

import com.zhishuan.model.security.ChatWsHandshakeInterceptor;
import com.zhishuan.model.web.ChatWebSocketHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final ChatWebSocketHandler chatWebSocketHandler;
    private final ChatWsHandshakeInterceptor chatWsHandshakeInterceptor;

    public WebSocketConfig(ChatWebSocketHandler chatWebSocketHandler,
                           ChatWsHandshakeInterceptor chatWsHandshakeInterceptor) {
        this.chatWebSocketHandler = chatWebSocketHandler;
        this.chatWsHandshakeInterceptor = chatWsHandshakeInterceptor;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(chatWebSocketHandler, "/api/model/chat/ws")
                .addInterceptors(chatWsHandshakeInterceptor)
                .setAllowedOrigins("*");
    }
}
