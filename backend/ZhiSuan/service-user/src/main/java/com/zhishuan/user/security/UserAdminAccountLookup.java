package com.zhishuan.user.security;

import com.zhishuan.common.security.AdminAccountLookup;
import com.zhishuan.user.domain.UserRow;
import com.zhishuan.user.repo.RoleRepository;
import com.zhishuan.user.repo.UserRepository;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class UserAdminAccountLookup implements AdminAccountLookup {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;

    public UserAdminAccountLookup(UserRepository userRepository, RoleRepository roleRepository) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
    }

    @Override
    public Integer findUserStatus(long userId) {
        UserRow user = userRepository.findById(userId);
        return user == null ? null : user.getStatus();
    }

    @Override
    public String findPhone(long userId) {
        UserRow user = userRepository.findById(userId);
        return user == null ? null : user.getPhone();
    }

    @Override
    public boolean hasAdminRole(long userId) {
        return roleRepository.hasAdminRole(userId);
    }

    @Override
    public List<String> listRoleCodes(long userId) {
        return roleRepository.listRoleCodes(userId);
    }

    @Override
    public List<String> listPermCodes(long userId) {
        return roleRepository.listPermCodes(userId);
    }
}
