package com.zhishuan.bill.config;

import com.zhishuan.bill.security.InternalAuthInterceptor;
import com.zhishuan.common.security.AdminAuthInterceptor;
import com.zhishuan.common.security.UserAuthInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final UserAuthInterceptor userAuthInterceptor;
    private final AdminAuthInterceptor adminAuthInterceptor;
    private final InternalAuthInterceptor internalAuthInterceptor;

    public WebMvcConfig(UserAuthInterceptor userAuthInterceptor,
                        AdminAuthInterceptor adminAuthInterceptor,
                        InternalAuthInterceptor internalAuthInterceptor) {
        this.userAuthInterceptor = userAuthInterceptor;
        this.adminAuthInterceptor = adminAuthInterceptor;
        this.internalAuthInterceptor = internalAuthInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(userAuthInterceptor)
                .addPathPatterns(
                        "/api/bill/wallet/**",
                        "/api/bill/ledger/mine",
                        "/api/bill/ledger/mine/**",
                        "/api/bill/usage/mine",
                        "/api/bill/usage/mine/**",
                        "/api/bill/alerts/**",
                        "/api/bill/pay/**"
                )
                .excludePathPatterns("/api/bill/pay/alipay/notify");
        registry.addInterceptor(adminAuthInterceptor)
                .addPathPatterns("/api/bill/admin/**");
        registry.addInterceptor(internalAuthInterceptor)
                .addPathPatterns("/api/bill/internal/**");
    }
}
