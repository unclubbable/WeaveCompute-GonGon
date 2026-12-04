package com.zhishuan.user.web;

import com.zhishuan.common.result.Result;
import com.zhishuan.user.service.AuthService;
import com.zhishuan.user.web.dto.AuthTokenResponse;
import com.zhishuan.user.web.dto.PasswordLoginRequest;
import com.zhishuan.user.web.dto.RegisterRequest;
import com.zhishuan.user.web.dto.SmsLoginRequest;
import com.zhishuan.user.web.dto.SmsSendRequest;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public Result<AuthTokenResponse> register(@Validated @RequestBody RegisterRequest request) {
        return Result.ok(authService.register(request.getPhone(), request.getPassword(), request.getNickname()));
    }

    @PostMapping("/login")
    public Result<AuthTokenResponse> login(@Validated @RequestBody PasswordLoginRequest request) {
        return Result.ok(authService.loginByPassword(request.getPhone(), request.getPassword()));
    }

    @PostMapping("/sms/send")
    public Result<Void> sendSms(@Validated @RequestBody SmsSendRequest request) {
        authService.sendSmsCode(request.getPhone());
        return Result.ok();
    }

    @PostMapping("/sms/login")
    public Result<AuthTokenResponse> smsLogin(@Validated @RequestBody SmsLoginRequest request) {
        return Result.ok(authService.loginBySms(request.getPhone(), request.getCode()));
    }
}
