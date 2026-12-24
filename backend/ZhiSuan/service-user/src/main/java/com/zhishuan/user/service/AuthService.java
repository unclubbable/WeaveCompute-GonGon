package com.zhishuan.user.service;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.user.client.BillClient;
import com.zhishuan.user.domain.UserRow;
import com.zhishuan.user.repo.UserRepository;
import com.zhishuan.common.security.JwtService;
import com.zhishuan.user.sms.SmsCodeService;
import com.zhishuan.user.web.dto.AuthTokenResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final BillClient billClient;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final SmsCodeService smsCodeService;

    public AuthService(UserRepository userRepository,
                       BillClient billClient,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       SmsCodeService smsCodeService) {
        this.userRepository = userRepository;
        this.billClient = billClient;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.smsCodeService = smsCodeService;
    }

    public AuthTokenResponse register(String phone, String password, String nickname) {
        if (userRepository.findByPhone(phone) != null) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "手机号已注册");
        }
        String hash = passwordEncoder.encode(password);
        String name = StringUtils.hasText(nickname) ? nickname.trim() : ("用户" + phone.substring(7));
        long userId = userRepository.insert(phone, hash, name);
        try {
            billClient.registerGift(userId);
        } catch (RuntimeException ex) {
            log.error("注册赠金失败，回滚用户 userId={}", userId, ex);
            userRepository.deleteById(userId);
            if (ex instanceof BusinessException) {
                throw ex;
            }
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "注册失败，请稍后重试");
        }
        return issueToken(userId, phone, name);
    }

    public AuthTokenResponse loginByPassword(String phone, String password) {
        UserRow user = requireActiveUser(phone);
        if (!StringUtils.hasText(user.getPasswordHash())
                || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new BusinessException(ResultCode.LOGIN_FAIL);
        }
        return issueToken(user.getId(), user.getPhone(), user.getNickname());
    }

    public void sendSmsCode(String phone) {
        smsCodeService.sendLoginCode(phone);
    }

    public AuthTokenResponse loginBySms(String phone, String code) {
        smsCodeService.verifyOrThrow(phone, code);
        UserRow user = userRepository.findByPhone(phone);
        if (user == null) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "手机号未注册，请先注册");
        }
        assertActive(user);
        return issueToken(user.getId(), user.getPhone(), user.getNickname());
    }

    private UserRow requireActiveUser(String phone) {
        UserRow user = userRepository.findByPhone(phone);
        if (user == null) {
            throw new BusinessException(ResultCode.LOGIN_FAIL);
        }
        assertActive(user);
        return user;
    }

    private void assertActive(UserRow user) {
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException(ResultCode.USER_DISABLED);
        }
    }

    private AuthTokenResponse issueToken(long userId, String phone, String nickname) {
        String token = jwtService.createToken(userId, phone);
        return new AuthTokenResponse(token, userId, phone, nickname);
    }
}
