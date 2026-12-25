package com.zhishuan.model.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 阿里云 OSS。密钥写 application-local.yml，勿提交。
 */
@Component
@ConfigurationProperties(prefix = "zhishuan.oss")
public class OssProperties {

    private String endpoint = "https://oss-cn-beijing.aliyuncs.com";
    private String region = "cn-beijing";
    private String bucketName = "java-cjw11";
    private String accessKeyId;
    private String accessKeySecret;
    /** 对象键前缀，避免与同桶其它项目冲突 */
    private String keyPrefix = "zhishuan";

    public String getEndpoint() {
        return endpoint;
    }

    public void setEndpoint(String endpoint) {
        this.endpoint = endpoint;
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }

    public String getBucketName() {
        return bucketName;
    }

    public void setBucketName(String bucketName) {
        this.bucketName = bucketName;
    }

    public String getAccessKeyId() {
        return accessKeyId;
    }

    public void setAccessKeyId(String accessKeyId) {
        this.accessKeyId = accessKeyId;
    }

    public String getAccessKeySecret() {
        return accessKeySecret;
    }

    public void setAccessKeySecret(String accessKeySecret) {
        this.accessKeySecret = accessKeySecret;
    }

    public String getKeyPrefix() {
        return keyPrefix;
    }

    public void setKeyPrefix(String keyPrefix) {
        this.keyPrefix = keyPrefix;
    }
}
