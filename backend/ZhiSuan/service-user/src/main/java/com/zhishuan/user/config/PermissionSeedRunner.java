package com.zhishuan.user.config;

import com.zhishuan.user.repo.RoleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 补齐管理端菜单/按钮权限种子，并绑到 SUPER（全量）与 OPS（模型相关）。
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
        long contracts = roleRepository.ensurePermission("menu:model:contracts", "厂商合同", "MENU", "menu:model");
        long channels = roleRepository.ensurePermission("menu:model:channels", "渠道与 Key", "MENU", "menu:model");
        long catalog = roleRepository.ensurePermission("menu:model:catalog", "模型目录", "MENU", "menu:model");
        long usage = roleRepository.ensurePermission("menu:model:usage", "流水三栏", "MENU", "menu:model");
        long btnContract = roleRepository.ensurePermission("btn:model:contract:edit", "编辑厂商合同", "BUTTON", "menu:model:contracts");
        long btnChannel = roleRepository.ensurePermission("btn:model:channel:edit", "编辑渠道与 Key", "BUTTON", "menu:model:channels");
        // 已有 btn:model:catalog:edit，确保存在
        long btnCatalog = roleRepository.ensurePermission("btn:model:catalog:edit", "改模型目录", "BUTTON", "menu:model:catalog");

        Long superId = roleRepository.findRoleIdByCode("SUPER");
        Long opsId = roleRepository.findRoleIdByCode("OPS");
        if (superId != null) {
            for (long permId : new long[]{contracts, channels, catalog, usage, btnContract, btnChannel, btnCatalog}) {
                roleRepository.bindRolePerm(superId, permId);
            }
            // 历史菜单也保证 SUPER 有
            for (String code : new String[]{
                    "menu:dashboard", "menu:user", "menu:bill", "menu:model",
                    "menu:compute", "menu:content", "menu:system", "btn:user:balance:grant"
            }) {
                Long pid = roleRepository.findPermIdByCode(code);
                if (pid != null) {
                    roleRepository.bindRolePerm(superId, pid);
                }
            }
        }
        if (opsId != null) {
            Long menuModel = roleRepository.findPermIdByCode("menu:model");
            if (menuModel != null) {
                roleRepository.bindRolePerm(opsId, menuModel);
            }
            for (long permId : new long[]{contracts, channels, catalog, usage, btnContract, btnChannel, btnCatalog}) {
                roleRepository.bindRolePerm(opsId, permId);
            }
        }
        log.info("管理端模型子菜单/按钮权限种子已对齐");
    }
}
