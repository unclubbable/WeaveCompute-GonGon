package com.zhishuan.bill.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "zhishuan.internal")
public class InternalProperties {

    private String token = "CHANGE_ME";

    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }
}
