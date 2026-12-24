package com.zhishuan.common.security;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 有 {@link AdminAccountLookup} 时装配 JWT 与共用拦截器；各服务 WebMvcConfig 只负责挂路径。
 */
@Configuration
@ConditionalOnClass(HandlerInterceptor.class)
@EnableConfigurationProperties(JwtProperties.class)
public class SecurityAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public JwtService jwtService(JwtProperties jwtProperties) {
        return new JwtService(jwtProperties);
    }

    @Bean
    @ConditionalOnBean(AdminAccountLookup.class)
    @ConditionalOnMissingBean
    public AdminAuthInterceptor adminAuthInterceptor(JwtService jwtService,
                                                     AdminAccountLookup accountLookup,
                                                     ObjectProvider<AdminPathPermSupport> pathPermSupport) {
        return new AdminAuthInterceptor(jwtService, accountLookup, pathPermSupport);
    }

    @Bean
    @ConditionalOnBean(AdminAccountLookup.class)
    @ConditionalOnMissingBean
    public UserAuthInterceptor userAuthInterceptor(JwtService jwtService,
                                                   AdminAccountLookup accountLookup) {
        return new UserAuthInterceptor(jwtService, accountLookup);
    }
}
