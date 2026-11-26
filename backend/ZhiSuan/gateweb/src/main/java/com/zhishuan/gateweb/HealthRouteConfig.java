package com.zhishuan.gateweb;

import com.zhishuan.common.result.Result;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;

import java.util.HashMap;
import java.util.Map;

import static org.springframework.web.reactive.function.server.RequestPredicates.GET;

/**
 * 网关自身健康检查（不依赖下游服务）。
 */
@Configuration
public class HealthRouteConfig {

    @Bean
    public RouterFunction<ServerResponse> healthRoute() {
        return RouterFunctions.route(GET("/health"), request -> {
            Map<String, Object> data = new HashMap<String, Object>();
            data.put("service", "gateweb");
            data.put("status", "UP");
            return ServerResponse.ok().bodyValue(Result.ok(data));
        });
    }
}
