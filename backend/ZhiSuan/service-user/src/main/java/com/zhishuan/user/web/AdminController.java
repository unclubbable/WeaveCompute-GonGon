package com.zhishuan.user.web;

import com.zhishuan.common.result.Result;
import com.zhishuan.user.security.AdminPrincipal;
import com.zhishuan.user.service.AdminService;
import com.zhishuan.user.web.dto.AdjustBalanceRequest;
import com.zhishuan.user.web.dto.AdjustBalanceResponse;
import com.zhishuan.user.web.dto.AdminLoginResponse;
import com.zhishuan.user.web.dto.AdminUserItem;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/me")
    public Result<AdminLoginResponse> me(@RequestAttribute(AdminPrincipal.REQUEST_ATTR) AdminPrincipal principal) {
        return Result.ok(adminService.me(principal));
    }

    @GetMapping("/users")
    public Result<List<AdminUserItem>> users(@RequestAttribute(AdminPrincipal.REQUEST_ATTR) AdminPrincipal principal,
                                             @RequestParam(defaultValue = "50") int limit) {
        return Result.ok(adminService.listUsers(principal, limit));
    }

    @PostMapping("/users/{userId}/balance")
    public Result<AdjustBalanceResponse> adjustBalance(
            @RequestAttribute(AdminPrincipal.REQUEST_ATTR) AdminPrincipal principal,
            @PathVariable long userId,
            @Validated @RequestBody AdjustBalanceRequest request) {
        return Result.ok(adminService.adjustBalance(
                principal,
                userId,
                request.getAmountCents(),
                Boolean.TRUE.equals(request.getPermanent()),
                request.getExpireAt(),
                request.getRemark()
        ));
    }
}
