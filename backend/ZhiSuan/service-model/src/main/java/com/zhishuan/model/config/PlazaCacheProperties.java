package com.zhishuan.model.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "zhishuan.plaza-cache")
public class PlazaCacheProperties {

    /** 是否启用 Redis 缓存广场目录；Redis 不可用时自动回源库 */
    private boolean enabled = true;
    /** 全量上架目录缓存 TTL（秒） */
    private long ttlSeconds = 300;

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public long getTtlSeconds() { return ttlSeconds; }
    public void setTtlSeconds(long ttlSeconds) { this.ttlSeconds = ttlSeconds; }
}
