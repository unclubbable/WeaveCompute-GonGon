package com.zhishuan.user.config;

import com.zhishuan.user.repo.RoleRepository;
import com.zhishuan.user.support.PermissionCodes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 补齐管理端菜单/按钮权限种子，并绑到 SUPER / OPS / FINANCE。
 *
 * <p>启动时幂等：new 权限行 ensurePermission 写入；内置角色绑定按需补授（不回收）；
 * 任意现存角色上的旧权限码会补授规范码（旧权限行与旧绑定保留不删）。</p>
 */
@Component
@Order(20)
public class PermissionSeedRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PermissionSeedRunner.class);

    private final RoleRepository roleRepository;

    public PermissionSeedRunner(RoleRepository roleRepository) {
        this.roleRepository = roleRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        // —— 模型（旧码行保留兼容；/model 路由不再挂 usage） ——
        long menuModel = roleRepository.ensurePermission("menu:model", "管理端·模型管理", "MENU", null);
        long contracts = roleRepository.ensurePermission("menu:model:contracts", "管理端·厂商合同", "MENU", "menu:model");
        long channels = roleRepository.ensurePermission("menu:model:channels", "管理端·渠道与 Key", "MENU", "menu:model");
        long catalog = roleRepository.ensurePermission("menu:model:catalog", "管理端·模型目录", "MENU", "menu:model");
        long usage = roleRepository.ensurePermission("menu:model:usage", "管理端·调用流水", "MENU", "menu:model");
        long btnContract = roleRepository.ensurePermission("btn:model:contract:edit", "管理端·编辑厂商合同", "BUTTON", "menu:model:contracts");
        long btnChannel = roleRepository.ensurePermission("btn:model:channel:edit", "管理端·编辑渠道与 Key", "BUTTON", "menu:model:channels");
        long btnCatalog = roleRepository.ensurePermission("btn:model:catalog:edit", "管理端·改模型目录", "BUTTON", "menu:model:catalog");
        // 旧挂模型下的用户 Key 码保留兼容
        roleRepository.ensurePermission("menu:model:keys", "管理端·用户 Key(旧)", "MENU", "menu:model");
        roleRepository.ensurePermission("btn:model:key:edit", "管理端·启停用户 Key(旧)", "BUTTON", "menu:model:keys");

        // —— 用户 ——
        long menuUser = roleRepository.ensurePermission("menu:user", "管理端·用户", "MENU", null);
        long menuClients = roleRepository.ensurePermission("menu:user:clients", "管理端·用户端用户", "MENU", "menu:user");
        long menuUserKeys = roleRepository.ensurePermission("menu:user:keys", "管理端·用户 Key", "MENU", "menu:user");
        long menuUserUsage = roleRepository.ensurePermission("menu:user:usage", "管理端·调用流水", "MENU", "menu:user");
        long btnUserKey = roleRepository.ensurePermission("btn:user:key:edit", "管理端·启停用户 Key", "BUTTON", "menu:user:keys");
        roleRepository.ensurePermission("menu:user:users", "管理端·用户列表(旧)", "MENU", "menu:user");
        long btnUserEdit = roleRepository.ensurePermission("btn:user:edit", "管理端·启停与升/降员工", "BUTTON", "menu:user");
        long btnBalance = roleRepository.ensurePermission("btn:user:balance:grant", "管理端·发放/扣减余额", "BUTTON", "menu:user");

        // —— 系统 ——
        long menuSystem = roleRepository.ensurePermission("menu:system", "管理端·系统管理", "MENU", null);
        long menuSysAdmins = roleRepository.ensurePermission("menu:system:admins", "管理端·管理端用户", "MENU", "menu:system");
        long menuSysRoles = roleRepository.ensurePermission("menu:system:roles", "管理端·角色列表", "MENU", "menu:system");
        long btnRoleEdit = roleRepository.ensurePermission("btn:user:role:edit", "管理端·新建/编辑角色", "BUTTON", "menu:system:roles");
        // 旧挂用户下的员工/角色码保留兼容
        roleRepository.ensurePermission("menu:user:admins", "管理端·管理端用户(旧)", "MENU", "menu:user");
        roleRepository.ensurePermission("menu:user:roles", "管理端·角色列表(旧)", "MENU", "menu:user");

        // —— 财务 ——
        long menuBill = roleRepository.ensurePermission("menu:bill", "管理端·财务与账本", "MENU", null);
        long menuFinance = roleRepository.ensurePermission("menu:bill:finance", "管理端·财务分析", "MENU", "menu:bill");
        long menuLedger = roleRepository.ensurePermission("menu:bill:ledger", "管理端·账户流水", "MENU", "menu:bill");
        long menuAlerts = roleRepository.ensurePermission("menu:bill:alerts", "管理端·余额预警", "MENU", "menu:bill");
        long btnAlertAck = roleRepository.ensurePermission("btn:bill:alert:ack", "管理端·确认余额预警", "BUTTON", "menu:bill:alerts");

        Long superId = roleRepository.findRoleIdByCode("SUPER");
        Long opsId = roleRepository.findRoleIdByCode("OPS");
        Long financeId = roleRepository.findRoleIdByCode("FINANCE");
        if (superId != null) {
            for (long permId : new long[]{
                    menuModel, contracts, channels, catalog, usage, btnContract, btnChannel, btnCatalog,
                    menuUser, menuClients, menuUserKeys, menuUserUsage, btnUserKey, btnUserEdit, btnBalance,
                    menuSystem, menuSysAdmins, menuSysRoles, btnRoleEdit,
                    menuBill, menuFinance, menuLedger, menuAlerts, btnAlertAck
            }) {
                roleRepository.bindRolePerm(superId, permId);
            }
        }
        if (opsId != null) {
            roleRepository.bindRolePerm(opsId, menuModel);
            for (long permId : new long[]{contracts, channels, catalog, usage, btnContract, btnChannel, btnCatalog}) {
                roleRepository.bindRolePerm(opsId, permId);
            }
            // OPS：保留旧 key/usage 入口，补规范码与用户父菜单
            for (long permId : new long[]{menuUserUsage, menuUser, menuUserKeys, btnUserKey}) {
                roleRepository.bindRolePerm(opsId, permId);
            }
        }
        if (financeId != null) {
            for (long permId : new long[]{
                    menuBill, menuFinance, menuLedger, menuAlerts, btnAlertAck,
                    menuUser, menuClients, menuUserUsage, btnBalance
            }) {
                roleRepository.bindRolePerm(financeId, permId);
            }
        }

        // 任意现存角色（含自定义角色）：旧码 → 规范码，补授对应规范权限（含父菜单）；旧绑定保留不删
        migrateLegacyPermissions();

        log.info("管理端菜单/按钮权限种子已对齐（用户 / 财务 / 模型 / 系统）");
    }

    private void migrateLegacyPermissions() {
        for (Map.Entry<String, List<String>> entry : PermissionCodes.legacyGrants().entrySet()) {
            String legacyCode = entry.getKey();
            if (roleRepository.findPermIdByCode(legacyCode) == null) {
                continue;
            }
            List<Long> roleIds = roleRepository.listRoleIdsByPermCode(legacyCode);
            if (roleIds.isEmpty()) {
                continue;
            }
            List<Long> targetPermIds = new ArrayList<>();
            for (String targetCode : entry.getValue()) {
                Long targetPermId = roleRepository.findPermIdByCode(targetCode);
                if (targetPermId == null) {
                    throw new IllegalStateException("权限迁移目标不存在: " + targetCode);
                }
                targetPermIds.add(targetPermId);
            }
            for (Long roleId : roleIds) {
                for (Long targetPermId : targetPermIds) {
                    roleRepository.bindRolePerm(roleId, targetPermId);
                }
            }
            log.info("权限兼容迁移 {} → {}（涉及 {} 个角色）", legacyCode, entry.getValue(), roleIds.size());
        }
    }
}
