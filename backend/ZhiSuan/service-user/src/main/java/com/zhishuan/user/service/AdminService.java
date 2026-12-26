package com.zhishuan.user.service;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.user.client.BillClient;
import com.zhishuan.user.client.ModelClient;
import com.zhishuan.user.domain.UserRow;
import com.zhishuan.user.repo.RoleRepository;
import com.zhishuan.user.repo.UserRepository;
import com.zhishuan.common.security.AdminPrincipal;
import com.zhishuan.common.security.JwtService;
import com.zhishuan.user.web.dto.AdjustBalanceResponse;
import com.zhishuan.user.web.dto.AdminLoginResponse;
import com.zhishuan.user.web.dto.AdminUserItem;
import com.zhishuan.user.web.dto.AuthTokenResponse;
import com.zhishuan.user.web.dto.UserOptionItem;
import com.zhishuan.user.support.PermissionCodes;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class AdminService {

    private static final String PERM_GRANT = "btn:user:balance:grant";
    private static final String PERM_EDIT = "btn:user:edit";
    private static final String PERM_ROLE_EDIT = "btn:user:role:edit";
    private static final String ROLE_SUPER = "SUPER";
    private static final DateTimeFormatter EXPIRE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter EXPIRE_FMT_T = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
    private static final DateTimeFormatter CREATED_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final java.util.regex.Pattern ROLE_CODE_PATTERN =
            java.util.regex.Pattern.compile("^[A-Z][A-Z0-9_]{1,31}$");

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final BillClient billClient;
    private final ModelClient modelClient;
    private final AuthService authService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AdminService(UserRepository userRepository,
                        RoleRepository roleRepository,
                        BillClient billClient,
                        ModelClient modelClient,
                        AuthService authService,
                        PasswordEncoder passwordEncoder,
                        JwtService jwtService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.billClient = billClient;
        this.modelClient = modelClient;
        this.authService = authService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public AdminLoginResponse login(String phone, String password) {
        UserRow user = userRepository.findByPhone(phone);
        if (user == null
                || !StringUtils.hasText(user.getPasswordHash())
                || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new BusinessException(ResultCode.LOGIN_FAIL);
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException(ResultCode.USER_DISABLED);
        }
        if (!roleRepository.hasAdminRole(user.getId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "非管理端用户");
        }
        List<String> roles = roleRepository.listRoleCodes(user.getId());
        List<String> perms = roleRepository.listPermCodes(user.getId());
        String token = jwtService.createToken(user.getId(), user.getPhone());
        return new AdminLoginResponse(token, user.getId(), user.getPhone(), user.getNickname(), roles, perms);
    }

    public AdminLoginResponse me(AdminPrincipal principal) {
        return new AdminLoginResponse(
                null,
                principal.getUserId(),
                principal.getPhone(),
                principal.getNickname(),
                principal.getRoles(),
                principal.getPermissions()
        );
    }

    public List<AdminUserItem> listUsers(AdminPrincipal principal, int limit, String kind) {
        requireAnyAdmin(principal);
        String normalized = normalizeUserKind(kind);
        List<UserRow> users = userRepository.listUsersByKind(limit, normalized);
        List<AdminUserItem> items = new ArrayList<AdminUserItem>();
        for (UserRow u : users) {
            items.add(toAdminUserItem(u));
        }
        return items;
    }

    /** 任意已登录管理员可用的用户选择器（不要求某个菜单权限）。 */
    public List<UserOptionItem> listUserOptions(AdminPrincipal principal, String q, String kind, int limit) {
        requireAnyAdmin(principal);
        return userRepository.listUserOptions(q, normalizeUserKind(kind), limit);
    }

    /**
     * 新版用户列表：服务端筛选/分页；stats 按 kind 范围全量，statusCounts 应用除 status 外的全部筛选。
     */
    public Map<String, Object> queryUsers(AdminPrincipal principal,
                                          String kind,
                                          Integer status,
                                          String roleCode,
                                          String q,
                                          Long userId,
                                          int page,
                                          int pageSize) {
        requireAnyAdmin(principal);
        String normalizedKind = normalizeUserKind(kind);
        if (status != null && status != 0 && status != 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "status 只能是 0 或 1");
        }
        int safePage = Math.max(1, page);
        int safePageSize = Math.max(1, Math.min(pageSize, 100));
        List<UserRow> users = userRepository.searchUsers(
                normalizedKind, status, roleCode, q, userId, safePage, safePageSize);
        List<AdminUserItem> items = new ArrayList<AdminUserItem>();
        for (UserRow u : users) {
            items.add(toAdminUserItem(u));
        }
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("items", items);
        data.put("total", userRepository.countUsers(normalizedKind, status, roleCode, q, userId));
        data.put("page", safePage);
        data.put("pageSize", safePageSize);
        data.put("stats", userRepository.userStats(normalizedKind));
        data.put("statusCounts", userRepository.userStatusCounts(normalizedKind, roleCode, q, userId));
        return data;
    }

    private AdminUserItem toAdminUserItem(UserRow u) {
        AdminUserItem item = new AdminUserItem();
        item.setUserId(u.getId());
        item.setPhone(u.getPhone());
        item.setPhoneMasked(maskPhone(u.getPhone()));
        item.setNickname(u.getNickname());
        item.setStatus(u.getStatus());
        item.setAvailableCents(billClient.availableCents(u.getId()));
        item.setRoles(roleRepository.listRoleCodes(u.getId()));
        if (u.getCreatedAt() != null) {
            item.setCreatedAt(u.getCreatedAt().format(CREATED_FMT));
        }
        return item;
    }

    /** 手机号脱敏：保留前 3 后 4；短号不泄露完整号码。 */
    private static String maskPhone(String phone) {
        if (!StringUtils.hasText(phone)) {
            return phone;
        }
        int len = phone.length();
        if (len <= 4) {
            return "****";
        }
        if (len <= 7) {
            return "****" + phone.substring(len - 4);
        }
        return phone.substring(0, 3) + "****" + phone.substring(len - 4);
    }

    private static String normalizeUserKind(String kind) {
        if (!StringUtils.hasText(kind)) {
            return "all";
        }
        String k = kind.trim().toLowerCase();
        if ("admin".equals(k) || "client".equals(k) || "all".equals(k)) {
            return k;
        }
        throw new BusinessException(ResultCode.PARAM_ERROR, "kind 只能是 client / admin / all");
    }

    public void updateStatus(AdminPrincipal principal, long targetUserId, int status) {
        if (!principal.hasPerm(PERM_EDIT)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无编辑用户权限");
        }
        if (status != 0 && status != 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "状态只能是 0 或 1");
        }
        if (principal.getUserId() == targetUserId && status != 1) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "不能停用当前登录账号");
        }
        UserRow target = userRepository.findById(targetUserId);
        if (target == null) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "用户不存在");
        }
        userRepository.updateStatus(targetUserId, status);
    }

    /** 管理端新建用户端账号：复用注册流程（密码校验/加密、重名校验、注册赠金规则一致）。 */
    public Map<String, Object> createUser(AdminPrincipal principal, String phone, String password, String nickname) {
        if (!principal.hasPerm(PERM_EDIT)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无新建用户权限");
        }
        AuthTokenResponse created = authService.register(phone, password, nickname);
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("userId", created.getUserId());
        data.put("phone", created.getPhone());
        data.put("nickname", created.getNickname());
        return data;
    }

    /** 删除用户：连同 user 库角色/账号，以及 bill/model 两库该用户的业务数据一起清理。 */
    @Transactional
    public Map<String, Object> deleteUser(AdminPrincipal principal, long targetUserId) {
        if (!principal.hasPerm(PERM_EDIT)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无删除用户权限");
        }
        if (principal.getUserId() == targetUserId) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "不能删除当前登录账号");
        }
        UserRow target = userRepository.findById(targetUserId);
        if (target == null) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "用户不存在");
        }
        List<String> targetRoles = roleRepository.listRoleCodes(targetUserId);
        if (targetRoles != null && targetRoles.contains(ROLE_SUPER)) {
            Long superRoleId = roleRepository.findRoleIdByCode(ROLE_SUPER);
            if (superRoleId != null && roleRepository.countUsersByRoleId(superRoleId) <= 1) {
                throw new BusinessException(ResultCode.BUSINESS_ERROR, "至少保留一个超级管理员账号");
            }
        }
        Map<String, Object> billDeleted = billClient.deleteUserData(targetUserId);
        Map<String, Object> modelDeleted = modelClient.deleteUserData(targetUserId);
        roleRepository.clearUserRoles(targetUserId);
        userRepository.deleteById(targetUserId);
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("userId", targetUserId);
        data.put("bill", billDeleted == null ? Collections.emptyMap() : billDeleted);
        data.put("model", modelDeleted == null ? Collections.emptyMap() : modelDeleted);
        return data;
    }

    public List<Map<String, Object>> listRoles(AdminPrincipal principal) {
        requireAnyAdmin(principal);
        List<Map<String, Object>> roles = roleRepository.listAllRoles();
        for (Map<String, Object> role : roles) {
            long id = ((Number) role.get("id")).longValue();
            String code = String.valueOf(role.get("roleCode"));
            role.put("permCodes", canonicalPermCodes(id));
            role.put("userCount", roleRepository.countUsersByRoleId(id));
            role.put("builtIn", ROLE_SUPER.equals(code));
        }
        return roles;
    }

    /**
     * 仅返回已落地的管理端菜单/按钮权限（动态路由 + 写按钮）。
     * 不含用户官网能力；也不展示尚未挂路由的占位菜单。
     */
    public List<Map<String, Object>> listPermissions(AdminPrincipal principal) {
        requireAnyAdmin(principal);
        List<Map<String, Object>> all = roleRepository.listAllPermissions();
        List<Map<String, Object>> filtered = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> p : all) {
            String code = p.get("permCode") == null ? "" : String.valueOf(p.get("permCode"));
            if (isAssignableAdminPerm(code) && !PermissionCodes.isLegacy(code)) {
                filtered.add(p);
            }
        }
        return filtered;
    }

    private static boolean isAssignableAdminPerm(String code) {
        if (!StringUtils.hasText(code)) {
            return false;
        }
        return code.startsWith("menu:user")
                || code.startsWith("menu:system")
                || code.startsWith("menu:model")
                || code.startsWith("menu:bill")
                || code.startsWith("btn:user")
                || code.startsWith("btn:model")
                || code.startsWith("btn:bill");
    }

    @Transactional
    public Map<String, Object> createRole(AdminPrincipal principal, String roleCode, String roleName, List<String> permCodes) {
        if (!principal.hasPerm(PERM_ROLE_EDIT)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无编辑角色权限");
        }
        String code = normalizeRoleCode(roleCode);
        String name = requireRoleName(roleName);
        if (roleRepository.findRoleIdByCode(code) != null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "角色码已存在");
        }
        Set<String> perms = normalizePermCodes(permCodes, false);
        long id = roleRepository.insertRole(code, name);
        replaceRolePerms(id, perms);
        return roleDetail(id);
    }

    @Transactional
    public Map<String, Object> updateRole(AdminPrincipal principal, long roleId, String roleName, List<String> permCodes) {
        if (!principal.hasPerm(PERM_ROLE_EDIT)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无编辑角色权限");
        }
        Map<String, Object> existing = roleRepository.findRoleById(roleId);
        if (existing == null) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "角色不存在");
        }
        String code = String.valueOf(existing.get("roleCode"));
        String name = requireRoleName(roleName);
        boolean isSuper = ROLE_SUPER.equals(code);
        Set<String> perms = normalizePermCodes(permCodes, isSuper);
        roleRepository.updateRoleName(roleId, name);
        replaceRolePerms(roleId, perms);
        return roleDetail(roleId);
    }

    @Transactional
    public void deleteRole(AdminPrincipal principal, long roleId) {
        if (!principal.hasPerm(PERM_ROLE_EDIT)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无编辑角色权限");
        }
        Map<String, Object> existing = roleRepository.findRoleById(roleId);
        if (existing == null) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "角色不存在");
        }
        String code = String.valueOf(existing.get("roleCode"));
        if (ROLE_SUPER.equals(code)) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "不能删除超级管理员角色");
        }
        int users = roleRepository.countUsersByRoleId(roleId);
        if (users > 0) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "仍有 " + users + " 个用户绑定该角色，请先解绑");
        }
        roleRepository.deleteRole(roleId);
    }

    @Transactional
    public void setUserRoles(AdminPrincipal principal, long targetUserId, List<String> roleCodes) {
        if (!principal.hasPerm(PERM_EDIT)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无编辑用户权限");
        }
        UserRow target = userRepository.findById(targetUserId);
        if (target == null) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "用户不存在");
        }

        Set<String> codes = new LinkedHashSet<String>();
        if (roleCodes != null) {
            for (String raw : roleCodes) {
                if (!StringUtils.hasText(raw)) {
                    continue;
                }
                codes.add(raw.trim());
            }
        }
        if (principal.getUserId() == targetUserId && codes.isEmpty()) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "不能清空当前账号的管理角色");
        }
        for (String code : codes) {
            if (roleRepository.findRoleIdByCode(code) == null) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "未知角色：" + code);
            }
        }

        roleRepository.clearUserRoles(targetUserId);
        for (String code : codes) {
            Long roleId = roleRepository.findRoleIdByCode(code);
            if (roleId != null) {
                roleRepository.bindUserRole(targetUserId, roleId);
            }
        }
    }

    public AdjustBalanceResponse adjustBalance(AdminPrincipal principal,
                                               long targetUserId,
                                               long amountCents,
                                               boolean permanent,
                                               String expireAtRaw,
                                               String remark) {
        if (!principal.hasPerm(PERM_GRANT)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无发放余额权限");
        }
        if (amountCents == 0L) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "金额不能为 0");
        }
        if (!StringUtils.hasText(remark)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "原因必填");
        }
        remark = remark.trim();
        if (remark.length() > 255) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "原因过长");
        }

        UserRow target = userRepository.findById(targetUserId);
        if (target == null) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "用户不存在");
        }

        String expireAt = null;
        if (amountCents > 0 && !permanent) {
            LocalDateTime parsed = parseExpireAt(expireAtRaw);
            if (parsed == null) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "非永久发放必须提供过期时间");
            }
            if (!parsed.isAfter(LocalDateTime.now())) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "过期时间必须晚于当前时间");
            }
            expireAt = parsed.format(EXPIRE_FMT);
        }

        Map<String, Object> data = billClient.adjust(targetUserId, amountCents, permanent, expireAt, remark);
        long avail = data.get("availableCents") instanceof Number
                ? ((Number) data.get("availableCents")).longValue() : 0L;
        Long batchId = null;
        if (data.get("batchId") instanceof Number) {
            batchId = ((Number) data.get("batchId")).longValue();
        }
        return new AdjustBalanceResponse(targetUserId, amountCents, avail, batchId);
    }

    private void requireAnyAdmin(AdminPrincipal principal) {
        if (principal == null || principal.getRoles() == null || principal.getRoles().isEmpty()) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
    }

    private Map<String, Object> roleDetail(long roleId) {
        Map<String, Object> role = roleRepository.findRoleById(roleId);
        if (role == null) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "角色不存在");
        }
        String code = String.valueOf(role.get("roleCode"));
        role.put("permCodes", canonicalPermCodes(roleId));
        role.put("userCount", roleRepository.countUsersByRoleId(roleId));
        role.put("builtIn", ROLE_SUPER.equals(code));
        return role;
    }

    /** 角色详情/列表统一返回规范权限码：旧码映射后去重，并保持稳定排序。 */
    private List<String> canonicalPermCodes(long roleId) {
        Set<String> codes = new LinkedHashSet<String>();
        for (String code : roleRepository.listPermCodesByRoleId(roleId)) {
            codes.add(PermissionCodes.canonicalOf(code));
        }
        List<String> sorted = new ArrayList<String>(codes);
        Collections.sort(sorted);
        return sorted;
    }

    private String normalizeRoleCode(String roleCode) {
        if (!StringUtils.hasText(roleCode)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "角色码必填");
        }
        String code = roleCode.trim().toUpperCase();
        if (!ROLE_CODE_PATTERN.matcher(code).matches()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "角色码须为大写字母开头，仅含大写字母/数字/下划线，2～32 位");
        }
        return code;
    }

    private String requireRoleName(String roleName) {
        if (!StringUtils.hasText(roleName)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "角色名称必填");
        }
        String name = roleName.trim();
        if (name.length() > 64) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "角色名称过长");
        }
        return name;
    }

    private Set<String> normalizePermCodes(List<String> permCodes, boolean ensureSuperSafety) {
        Set<String> codes = new LinkedHashSet<String>();
        if (permCodes != null) {
            for (String raw : permCodes) {
                if (!StringUtils.hasText(raw)) {
                    continue;
                }
                codes.add(PermissionCodes.canonicalOf(raw.trim()));
            }
        }
        if (ensureSuperSafety) {
            codes.add("menu:system");
            codes.add("menu:system:roles");
            codes.add(PERM_ROLE_EDIT);
        }
        // 子菜单/按钮自动带上父菜单，避免有页无父
        Set<String> withParents = new LinkedHashSet<String>(codes);
        for (String code : codes) {
            String parent = roleRepository.findParentCode(code);
            int guard = 0;
            while (StringUtils.hasText(parent) && guard++ < 8) {
                withParents.add(parent);
                parent = roleRepository.findParentCode(parent);
            }
        }
        for (String code : withParents) {
            if (roleRepository.findPermIdByCode(code) == null) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "未知权限：" + code);
            }
        }
        return withParents;
    }

    private void replaceRolePerms(long roleId, Set<String> permCodes) {
        roleRepository.clearRolePerms(roleId);
        for (String code : permCodes) {
            Long permId = roleRepository.findPermIdByCode(code);
            if (permId != null) {
                roleRepository.bindRolePerm(roleId, permId);
            }
        }
    }

    private LocalDateTime parseExpireAt(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        String text = raw.trim().replace('T', ' ');
        if (text.length() == 16) {
            text = text + ":00";
        }
        try {
            return LocalDateTime.parse(text, EXPIRE_FMT);
        } catch (DateTimeParseException ignore) {
            // fallthrough
        }
        try {
            return LocalDateTime.parse(raw.trim(), EXPIRE_FMT_T);
        } catch (DateTimeParseException ex) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "过期时间格式错误，例：2026-12-31 23:59:59");
        }
    }
}
