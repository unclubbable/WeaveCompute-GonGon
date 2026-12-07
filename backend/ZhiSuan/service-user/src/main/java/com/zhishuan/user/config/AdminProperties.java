package com.zhishuan.user.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "zhishuan.admin")
public class AdminProperties {

    /** 启动时若该手机号存在且无管理角色，则自动绑 SUPER（仅本地/联调用） */
    private String bootstrapPhone = "";

    public String getBootstrapPhone() {
        return bootstrapPhone;
    }

    public void setBootstrapPhone(String bootstrapPhone) {
        this.bootstrapPhone = bootstrapPhone;
    }
}
