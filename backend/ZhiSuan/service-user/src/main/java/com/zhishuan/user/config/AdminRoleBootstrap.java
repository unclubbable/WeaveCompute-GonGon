package com.zhishuan.user.config;

import com.zhishuan.user.domain.UserRow;
import com.zhishuan.user.repo.RoleRepository;
import com.zhishuan.user.repo.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class AdminRoleBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminRoleBootstrap.class);

    private final AdminProperties adminProperties;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;

    public AdminRoleBootstrap(AdminProperties adminProperties,
                              UserRepository userRepository,
                              RoleRepository roleRepository) {
        this.adminProperties = adminProperties;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        String phone = adminProperties.getBootstrapPhone();
        if (!StringUtils.hasText(phone)) {
            return;
        }
        phone = phone.trim();
        UserRow user = userRepository.findByPhone(phone);
        if (user == null) {
            log.warn("admin bootstrap-phone={} 用户不存在，跳过绑角色", phone);
            return;
        }
        if (roleRepository.hasAdminRole(user.getId())) {
            return;
        }
        Long roleId = roleRepository.findRoleIdByCode("SUPER");
        if (roleId == null) {
            log.error("未找到 SUPER 角色，请先执行 sql/01_schema_v1.sql 种子");
            return;
        }
        roleRepository.bindUserRole(user.getId(), roleId);
        log.info("已为手机号 {} (userId={}) 绑定 SUPER", phone, user.getId());
    }
}
