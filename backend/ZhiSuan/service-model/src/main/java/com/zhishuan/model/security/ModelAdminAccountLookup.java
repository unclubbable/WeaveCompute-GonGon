package com.zhishuan.model.security;

import com.zhishuan.common.security.AdminAccountLookup;
import com.zhishuan.model.repo.UserAdminRepository;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ModelAdminAccountLookup implements AdminAccountLookup {

    private final UserAdminRepository userAdminRepository;

    public ModelAdminAccountLookup(UserAdminRepository userAdminRepository) {
        this.userAdminRepository = userAdminRepository;
    }

    @Override
    public Integer findUserStatus(long userId) {
        return userAdminRepository.findUserStatus(userId);
    }

    @Override
    public String findPhone(long userId) {
        return userAdminRepository.findPhone(userId);
    }

    @Override
    public boolean hasAdminRole(long userId) {
        return userAdminRepository.hasAdminRole(userId);
    }

    @Override
    public List<String> listRoleCodes(long userId) {
        return userAdminRepository.listRoleCodes(userId);
    }

    @Override
    public List<String> listPermCodes(long userId) {
        return userAdminRepository.listPermCodes(userId);
    }
}
