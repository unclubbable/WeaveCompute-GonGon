package com.zhishuan.model.service;

import com.aliyun.oss.ClientBuilderConfiguration;
import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.common.auth.DefaultCredentialProvider;
import com.aliyun.oss.common.comm.SignVersion;
import com.aliyun.oss.model.ObjectMetadata;
import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.model.config.OssProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

/**
 * 阿里云 OSS 读写删除。对象键写入 zs_file.oss_path。
 */
@Component
public class OssObjectStore {

    private final OssProperties props;

    public OssObjectStore(OssProperties props) {
        this.props = props;
    }

    public String put(String objectKey, byte[] bytes, String contentType) {
        requireConfigured();
        if (!StringUtils.hasText(objectKey) || bytes == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "OSS 上传参数不合法");
        }
        OSS client = buildClient();
        try {
            ObjectMetadata meta = new ObjectMetadata();
            meta.setContentLength(bytes.length);
            if (StringUtils.hasText(contentType)) {
                meta.setContentType(contentType);
            }
            client.putObject(props.getBucketName(), objectKey, new ByteArrayInputStream(bytes), meta);
            return objectKey;
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "文件上传到 OSS 失败");
        } finally {
            client.shutdown();
        }
    }

    public byte[] get(String objectKey) {
        requireConfigured();
        if (!StringUtils.hasText(objectKey)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文件路径不存在");
        }
        OSS client = buildClient();
        try (InputStream in = client.getObject(props.getBucketName(), objectKey).getObjectContent()) {
            return in.readAllBytes();
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "从 OSS 读取文件失败");
        } finally {
            client.shutdown();
        }
    }

    public void deleteQuietly(String objectKey) {
        if (!StringUtils.hasText(objectKey) || !isConfigured()) {
            return;
        }
        OSS client = null;
        try {
            client = buildClient();
            client.deleteObject(props.getBucketName(), objectKey);
        } catch (Exception ignore) {
            // best-effort
        } finally {
            if (client != null) {
                client.shutdown();
            }
        }
    }

    public String joinKey(String... parts) {
        StringBuilder sb = new StringBuilder();
        String prefix = props.getKeyPrefix();
        if (StringUtils.hasText(prefix)) {
            sb.append(trimSlashes(prefix));
        }
        if (parts != null) {
            for (String part : parts) {
                if (!StringUtils.hasText(part)) continue;
                if (sb.length() > 0) sb.append('/');
                sb.append(trimSlashes(part));
            }
        }
        return sb.toString();
    }

    private OSS buildClient() {
        ClientBuilderConfiguration conf = new ClientBuilderConfiguration();
        conf.setSignatureVersion(SignVersion.V4);
        return OSSClientBuilder.create()
                .endpoint(props.getEndpoint())
                .credentialsProvider(new DefaultCredentialProvider(
                        props.getAccessKeyId().trim(),
                        props.getAccessKeySecret().trim()))
                .clientConfiguration(conf)
                .region(props.getRegion())
                .build();
    }

    private void requireConfigured() {
        if (!isConfigured()) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "OSS 未配置，请在 application-local.yml 填写 zhishuan.oss 密钥");
        }
    }

    private boolean isConfigured() {
        return StringUtils.hasText(props.getEndpoint())
                && StringUtils.hasText(props.getRegion())
                && StringUtils.hasText(props.getBucketName())
                && StringUtils.hasText(props.getAccessKeyId())
                && StringUtils.hasText(props.getAccessKeySecret())
                && !"CHANGE_ME".equals(props.getAccessKeyId().trim())
                && !"CHANGE_ME".equals(props.getAccessKeySecret().trim());
    }

    private static String trimSlashes(String s) {
        String t = s.trim();
        while (t.startsWith("/")) t = t.substring(1);
        while (t.endsWith("/")) t = t.substring(0, t.length() - 1);
        return t;
    }
}
