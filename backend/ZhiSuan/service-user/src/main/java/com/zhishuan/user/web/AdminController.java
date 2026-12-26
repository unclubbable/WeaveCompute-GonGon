package com.zhishuan.user.web;

import com.zhishuan.common.result.Result;
import com.zhishuan.common.security.AdminPrincipal;
import com.zhishuan.common.security.RequirePerm;
import com.zhishuan.user.service.AdminRouterService;
import com.zhishuan.user.service.AdminService;
import com.zhishuan.user.web.dto.AdjustBalanceRequest;
import com.zhishuan.user.web.dto.AdjustBalanceResponse;
import com.zhishuan.user.web.dto.AdminLoginResponse;
import com.zhishuan.user.web.dto.AdminUserItem;
import com.zhishuan.user.web.dto.CreateUserRequest;
import com.zhishuan.user.web.dto.SaveRoleRequest;
import com.zhishuan.user.web.dto.UpdateUserRolesRequest;
import com.zhishuan.user.web.dto.UpdateUserStatusRequest;
import com.zhishuan.user.web.dto.UserOptionItem;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;
    private final AdminRouterService adminRouterService;

    public AdminController(AdminService adminService, AdminRouterService adminRouterService) {
        this.adminService = adminService;
        this.adminRouterService = adminRouterService;
    }

    @GetMapping("/me")
    public Result<AdminLoginResponse> me(@RequestAttribute(AdminPrincipal.REQUEST_ATTR) AdminPrincipal principal) {
        return Result.ok(adminService.me(principal));
    }

    /** 若依风格：当前管理员可见的动态路由树 */
    @GetMapping("/routers")
    public Result<List<Map<String, Object>>> routers(
            @RequestAttribute(AdminPrincipal.REQUEST_ATTR) AdminPrincipal principal) {
        return Result.ok(adminRouterService.routersFor(principal));
    }

    /**
     * @param kind client=无管理角色的用户端账号；admin=已绑管理角色；all=全部
     */
    @RequirePerm("menu:user")
    @GetMapping("/users")
    public Result<List<AdminUserItem>> users(@RequestAttribute(AdminPrincipal.REQUEST_ATTR) AdminPrincipal principal,
                                             @RequestParam(defaultValue = "50") int limit,
                                             @RequestParam(defaultValue = "all") String kind) {
        return Result.ok(adminService.listUsers(principal, limit, kind));
    }

    /**
     * 用户选择器：任意已登录管理员即可（AdminAuthInterceptor 已要求管理角色），不要求某个菜单权限。
     */
    @GetMapping("/user-options")
    public Result<List<UserOptionItem>> userOptions(
            @RequestAttribute(AdminPrincipal.REQUEST_ATTR) AdminPrincipal principal,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "all") String kind,
            @RequestParam(defaultValue = "20") int limit) {
        return Result.ok(adminService.listUserOptions(principal, q, kind, limit));
    }

    /**
     * 新版用户列表：服务端筛选/分页。kind=all|client|admin，status=0/1，roleCode、q、userId。
     */
    @RequirePerm("menu:user")
    @GetMapping("/users/query")
    public Result<Map<String, Object>> queryUsers(
            @RequestAttribute(AdminPrincipal.REQUEST_ATTR) AdminPrincipal principal,
            @RequestParam(defaultValue = "all") String kind,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String roleCode,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long userId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        return Result.ok(adminService.queryUsers(
                principal, kind, status, roleCode, q, userId, page, pageSize));
    }

    @RequirePerm(value = "menu:user", writeBtn = "btn:user:edit")
    @PutMapping("/users/{userId}/status")
    public Result<Void> updateStatus(
            @RequestAttribute(AdminPrincipal.REQUEST_ATTR) AdminPrincipal principal,
            @PathVariable long userId,
            @Validated @RequestBody UpdateUserStatusRequest request) {
        adminService.updateStatus(principal, userId, request.getStatus());
        return Result.ok();
    }

    /** 新建用户端账号（管理端）；角色由后续「升为管理端」维护。 */
    @RequirePerm(value = {"menu:user", "menu:system", "menu:system:admins", "menu:user:admins"},
            writeBtn = "btn:user:edit")
    @PostMapping("/users")
    public Result<Map<String, Object>> createUser(
            @RequestAttribute(AdminPrincipal.REQUEST_ATTR) AdminPrincipal principal,
            @Validated @RequestBody CreateUserRequest request) {
        return Result.ok(adminService.createUser(principal, request.getPhone(), request.getPassword(), request.getNickname()));
    }

    /** 删除用户（含该用户 Key、会话、调用、流水、预警与余额数据）；不能删除自己或最后一个 SUPER。 */
    @RequirePerm(value = {"menu:user", "menu:system", "menu:system:admins", "menu:user:admins"},
            writeBtn = "btn:user:edit")
    @DeleteMapping("/users/{userId}")
    public Result<Map<String, Object>> deleteUser(
            @RequestAttribute(AdminPrincipal.REQUEST_ATTR) AdminPrincipal principal,
            @PathVariable long userId) {
        return Result.ok(adminService.deleteUser(principal, userId));
    }

    @RequirePerm({"menu:user", "menu:system", "menu:system:roles", "menu:user:roles"})
    @GetMapping("/roles")
    public Result<List<Map<String, Object>>> roles(
            @RequestAttribute(AdminPrincipal.REQUEST_ATTR) AdminPrincipal principal) {
        return Result.ok(adminService.listRoles(principal));
    }

    @RequirePerm({"menu:user", "menu:system", "menu:system:roles", "menu:user:roles"})
    @GetMapping("/permissions")
    public Result<List<Map<String, Object>>> permissions(
            @RequestAttribute(AdminPrincipal.REQUEST_ATTR) AdminPrincipal principal) {
        return Result.ok(adminService.listPermissions(principal));
    }

    @RequirePerm(value = {"menu:user", "menu:system", "menu:system:roles", "menu:user:roles"},
            writeBtn = "btn:user:role:edit")
    @PostMapping("/roles")
    public Result<Map<String, Object>> createRole(
            @RequestAttribute(AdminPrincipal.REQUEST_ATTR) AdminPrincipal principal,
            @RequestBody SaveRoleRequest request) {
        return Result.ok(adminService.createRole(
                principal,
                request == null ? null : request.getRoleCode(),
                request == null ? null : request.getRoleName(),
                request == null ? null : request.getPermCodes()
        ));
    }

    @RequirePerm(value = {"menu:user", "menu:system", "menu:system:roles", "menu:user:roles"},
            writeBtn = "btn:user:role:edit")
    @PutMapping("/roles/{roleId}")
    public Result<Map<String, Object>> updateRole(
            @RequestAttribute(AdminPrincipal.REQUEST_ATTR) AdminPrincipal principal,
            @PathVariable long roleId,
            @RequestBody SaveRoleRequest request) {
        return Result.ok(adminService.updateRole(
                principal,
                roleId,
                request == null ? null : request.getRoleName(),
                request == null ? null : request.getPermCodes()
        ));
    }

    @RequirePerm(value = {"menu:user", "menu:system", "menu:system:roles", "menu:user:roles"},
            writeBtn = "btn:user:role:edit")
    @DeleteMapping("/roles/{roleId}")
    public Result<Void> deleteRole(
            @RequestAttribute(AdminPrincipal.REQUEST_ATTR) AdminPrincipal principal,
            @PathVariable long roleId) {
        adminService.deleteRole(principal, roleId);
        return Result.ok();
    }

    @RequirePerm(value = "menu:user", writeBtn = "btn:user:edit")
    @PutMapping("/users/{userId}/roles")
    public Result<Void> updateRoles(
            @RequestAttribute(AdminPrincipal.REQUEST_ATTR) AdminPrincipal principal,
            @PathVariable long userId,
            @RequestBody UpdateUserRolesRequest request) {
        adminService.setUserRoles(principal, userId, request == null ? null : request.getRoleCodes());
        return Result.ok();
    }

    @RequirePerm(value = "menu:user", writeBtn = "btn:user:balance:grant")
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
