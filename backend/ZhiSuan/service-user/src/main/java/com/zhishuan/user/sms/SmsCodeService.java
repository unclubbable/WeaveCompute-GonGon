package com.zhishuan.user.sms;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.common.sms.SmsVerifyCodeSender;
import com.zhishuan.user.config.SmsProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.concurrent.ThreadLocalRandom;

@Service
public class SmsCodeService {

    private static final Logger log = LoggerFactory.getLogger(SmsCodeService.class);

    private final SmsCodeStore store;
    private final SmsProperties properties;
    private final SmsVerifyCodeSender smsVerifyCodeSender;

    public SmsCodeService(SmsCodeStore store, SmsProperties properties, SmsVerifyCodeSender smsVerifyCodeSender) {
        this.store = store;
        this.properties = properties;
        this.smsVerifyCodeSender = smsVerifyCodeSender;
    }

    public void sendLoginCode(String phone) {
        if (store.tooFrequent(phone, properties.getSendIntervalSeconds())) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "发送太频繁，请稍后再试");
        }
        String code = String.format("%06d", ThreadLocalRandom.current().nextInt(0, 1_000_000));
        int minutes = Math.max(1, (properties.getCodeTtlSeconds() + 59) / 60);
        try {
            smsVerifyCodeSender.send(phone, code, String.valueOf(minutes));
        } catch (Exception e) {
            log.error("发送验证码失败 phone={}: {}", phone, e.getMessage());
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "验证码发送失败，请稍后重试");
        }
        store.save(phone, code, properties.getCodeTtlSeconds());
        store.markSent(phone, properties.getSendIntervalSeconds());
        log.info("验证码已发送 phone={} ttl={}s", phone, properties.getCodeTtlSeconds());
    }

    public void verifyOrThrow(String phone, String code) {
        String cached = store.get(phone);
        if (cached == null || !cached.equals(code)) {
            throw new BusinessException(ResultCode.SMS_CODE_ERROR);
        }
        store.remove(phone);
    }
}
