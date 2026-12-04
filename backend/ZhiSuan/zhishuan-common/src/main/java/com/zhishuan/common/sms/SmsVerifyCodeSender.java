package com.zhishuan.common.sms;

import com.aliyun.dypnsapi20170525.Client;
import com.aliyun.dypnsapi20170525.models.SendSmsVerifyCodeRequest;
import com.aliyun.dypnsapi20170525.models.SendSmsVerifyCodeResponse;
import com.aliyun.tea.TeaException;
import com.aliyun.teaopenapi.models.Config;
import com.aliyun.teautil.models.RuntimeOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 公共短信验证码发送（迁自讯家 SmsVerifyCodeSender）。
 */
@Component
public class SmsVerifyCodeSender {

    private static final Logger log = LoggerFactory.getLogger(SmsVerifyCodeSender.class);

    private final AliyunSmsProperties aliyunSmsProperties;

    public SmsVerifyCodeSender(AliyunSmsProperties aliyunSmsProperties) {
        this.aliyunSmsProperties = aliyunSmsProperties;
    }

    public void send(String phone, String code, String min) throws Exception {
        if (!StringUtils.hasText(aliyunSmsProperties.getAccessKeyId())
                || !StringUtils.hasText(aliyunSmsProperties.getAccessKeySecret())
                || "CHANGE_ME".equals(aliyunSmsProperties.getAccessKeyId())
                || "CHANGE_ME".equals(aliyunSmsProperties.getAccessKeySecret())) {
            log.warn("未配置 aliyun.accessKeyId/accessKeySecret，跳过真实短信。phone={}, code={}", phone, code);
            return;
        }

        Config config = new Config()
                .setAccessKeyId(aliyunSmsProperties.getAccessKeyId())
                .setAccessKeySecret(aliyunSmsProperties.getAccessKeySecret())
                .setEndpoint(aliyunSmsProperties.getEndpoint());
        Client client = new Client(config);

        SendSmsVerifyCodeRequest request = new SendSmsVerifyCodeRequest()
                .setPhoneNumber(phone)
                .setSignName(aliyunSmsProperties.getSignName())
                .setTemplateCode(aliyunSmsProperties.getTemplateCode())
                .setTemplateParam("{\"code\":\"" + code + "\",\"min\":\"" + min + "\"}");
        RuntimeOptions runtime = new RuntimeOptions();
        try {
            SendSmsVerifyCodeResponse resp = client.sendSmsVerifyCodeWithOptions(request, runtime);
            Integer status = resp != null ? resp.getStatusCode() : null;
            log.info("短信发送成功 phone={} statusCode={}", phone, status != null ? status : "unknown");
        } catch (TeaException error) {
            Object recommend = error.getData() != null ? error.getData().get("Recommend") : null;
            log.error("短信发送失败: {}, recommend={}", error.getMessage(), recommend);
            throw error;
        } catch (Exception e) {
            log.error("短信发送异常: {}", e.getMessage(), e);
            throw e;
        }
    }
}
