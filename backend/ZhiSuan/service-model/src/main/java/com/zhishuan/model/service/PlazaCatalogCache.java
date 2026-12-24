package com.zhishuan.model.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhishuan.model.config.PlazaCacheProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 广场目录 Redis 缓存：公开列表读多写少。
 * 管理端改目录后调用 {@link #evict()}；Redis 故障时透明回源，不拖垮接口。
 */
@Service
public class PlazaCatalogCache {

    private static final Logger log = LoggerFactory.getLogger(PlazaCatalogCache.class);
    /**
     * v2：广场公开字段加入 logoUrl / providerLogo（完整 data URL）后升级 key，避免命中缺 logo 的旧 v1 缓存。
     * 旧 v1 不再读取；Redis 不可用时仍按原逻辑回源数据库。
     */
    public static final String KEY_SHELF = "zhishuan:model:plaza:shelf:v2";

    private final PlazaCacheProperties properties;
    private final ObjectProvider<StringRedisTemplate> redisProvider;
    private final ObjectMapper objectMapper;

    public PlazaCatalogCache(PlazaCacheProperties properties,
                             ObjectProvider<StringRedisTemplate> redisProvider,
                             ObjectMapper objectMapper) {
        this.properties = properties;
        this.redisProvider = redisProvider;
        this.objectMapper = objectMapper;
    }

    public List<Map<String, Object>> getOrLoad(Supplier<List<Map<String, Object>>> loader) {
        if (!properties.isEnabled()) {
            return loader.get();
        }
        StringRedisTemplate redis = redisProvider.getIfAvailable();
        if (redis == null) {
            return loader.get();
        }
        try {
            String json = redis.opsForValue().get(KEY_SHELF);
            if (json != null && !json.isBlank()) {
                return objectMapper.readValue(json, new TypeReference<List<Map<String, Object>>>() {});
            }
        } catch (Exception ex) {
            log.warn("广场目录读缓存失败，回源库: {}", ex.getMessage());
        }

        List<Map<String, Object>> fresh = loader.get();
        try {
            String json = objectMapper.writeValueAsString(fresh);
            long ttl = Math.max(30, properties.getTtlSeconds());
            redis.opsForValue().set(KEY_SHELF, json, Duration.ofSeconds(ttl));
        } catch (Exception ex) {
            log.warn("广场目录写缓存失败（已返回库数据）: {}", ex.getMessage());
        }
        return fresh;
    }

    public void evict() {
        if (!properties.isEnabled()) {
            return;
        }
        StringRedisTemplate redis = redisProvider.getIfAvailable();
        if (redis == null) {
            return;
        }
        try {
            redis.delete(KEY_SHELF);
        } catch (Exception ex) {
            log.warn("广场目录清缓存失败: {}", ex.getMessage());
        }
    }
}
