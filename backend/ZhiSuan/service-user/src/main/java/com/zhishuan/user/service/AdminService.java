package com.zhishuan.user.service;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.user.domain.UserRow;
import com.zhishuan.user.repo.BillRepository;
import com.zhishuan.user.repo.RoleRepository;
import com.zhishuan.user.repo.UserRepository;
import com.zhishuan.user.security.AdminPrincipal;
import com.zhishuan.user.security.JwtService;
import com.zhishuan.user.web.dto.AdjustBalanceResponse;
import com.zhishuan.user.web.dto.AdminLoginResponse;
import com.zhishuan.user.web.dto.AdminUserItem;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class AdminService {

    private static final String PERM_GRANT = "btn:user:balance:grant";
    private static final DateTimeFormatter EXPIRE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter EXPIRE_FMT_T = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final BillRepository billRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TransactionTemplate billTx;

    public AdminService(UserRepository userRepository,
                        RoleRepository roleRepository,
                        BillRepository billRepository,
                        PasswordEncoder passwordEncoder,
                        JwtService jwtService,
                        @Qualifier("billTransactionManager") PlatformTransactionManager billTransactionManager) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.billRepository = billRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.billTx = new TransactionTemplate(billTransactionManager);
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

    public List<AdminUserItem> listUsers(AdminPrincipal principal, int limit) {
        requireAnyAdmin(principal);
        List<UserRow> users = userRepository.listUsers(limit);
        List<Long> ids = new ArrayList<Long>();
        for (UserRow u : users) {
            ids.add(u.getId());
        }
        Map<Long, Long> balanceMap = billRepository.sumAvailableCentsByUserIds(ids);
        List<AdminUserItem> items = new ArrayList<AdminUserItem>();
        for (UserRow u : users) {
            AdminUserItem item = new AdminUserItem();
            item.setUserId(u.getId());
            item.setPhone(u.getPhone());
            item.setNickname(u.getNickname());
            item.setStatus(u.getStatus());
            item.setAvailableCents(balanceMap.getOrDefault(u.getId(), 0L));
            item.setRoles(roleRepository.listRoleCodes(u.getId()));
            items.add(item);
        }
        return items;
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

        final String remarkFinal = remark;
        if (amountCents > 0) {
            LocalDateTime expireAt = null;
            if (!permanent) {
                expireAt = parseExpireAt(expireAtRaw);
                if (expireAt == null) {
                    throw new BusinessException(ResultCode.PARAM_ERROR, "非永久发放必须提供过期时间");
                }
                if (!expireAt.isAfter(LocalDateTime.now())) {
                    throw new BusinessException(ResultCode.PARAM_ERROR, "过期时间必须晚于当前时间");
                }
            }
            final LocalDateTime expireFinal = expireAt;
            final boolean permanentFinal = permanent;
            return billTx.execute(status -> {
                long batchId = billRepository.insertAdminGrant(
                        targetUserId, amountCents, permanentFinal, expireFinal, remarkFinal
                );
                long avail = billRepository.sumAvailableCents(targetUserId);
                return new AdjustBalanceResponse(targetUserId, amountCents, avail, batchId);
            });
        }

        long deduct = -amountCents;
        try {
            Long after = billTx.execute(status -> billRepository.deductAvailable(targetUserId, deduct, remarkFinal));
            return new AdjustBalanceResponse(targetUserId, amountCents, after, null);
        } catch (IllegalStateException ex) {
            throw new BusinessException(ResultCode.BALANCE_NOT_ENOUGH);
        }
    }

    private void requireAnyAdmin(AdminPrincipal principal) {
        if (principal == null || principal.getRoles() == null || principal.getRoles().isEmpty()) {
            throw new BusinessException(ResultCode.FORBIDDEN);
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
