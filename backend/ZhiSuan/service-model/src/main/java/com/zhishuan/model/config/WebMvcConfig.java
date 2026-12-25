package com.zhishuan.model.config;

import com.zhishuan.common.security.AdminAuthInterceptor;
import com.zhishuan.common.security.UserAuthInterceptor;
import com.zhishuan.model.security.ApiKeyAuthInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final AdminAuthInterceptor adminAuthInterceptor;
    private final UserAuthInterceptor userAuthInterceptor;
    private final ApiKeyAuthInterceptor apiKeyAuthInterceptor;

    public WebMvcConfig(AdminAuthInterceptor adminAuthInterceptor,
                        UserAuthInterceptor userAuthInterceptor,
                        ApiKeyAuthInterceptor apiKeyAuthInterceptor) {
        this.adminAuthInterceptor = adminAuthInterceptor;
        this.userAuthInterceptor = userAuthInterceptor;
        this.apiKeyAuthInterceptor = apiKeyAuthInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(adminAuthInterceptor)
                .addPathPatterns("/api/model/admin/**");
        registry.addInterceptor(userAuthInterceptor)
                .addPathPatterns(
                        "/api/model/key/**",
                        "/api/model/chat/sessions",
                        "/api/model/chat/sessions/**",
                        "/api/model/chat/files",
                        "/api/model/chat/files/**"
                );
        registry.addInterceptor(apiKeyAuthInterceptor)
                .addPathPatterns("/api/model/v1/**");
    }
}
