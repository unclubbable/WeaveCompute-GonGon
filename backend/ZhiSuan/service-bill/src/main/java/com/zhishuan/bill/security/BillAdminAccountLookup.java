package com.zhishuan.bill.security;

import com.zhishuan.bill.repo.UserAuthRepository;
import com.zhishuan.common.security.AdminAccountLookup;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class BillAdminAccountLookup implements AdminAccountLookup {

    private final UserAuthRepository userAuthRepository;

    public BillAdminAccountLookup(UserAuthRepository userAuthRepository) {
        this.userAuthRepository = userAuthRepository;
    }

    @Override
    public Integer findUserStatus(long userId) {
        return userAuthRepository.findUserStatus(userId);
    }

    @Override
    public String findPhone(long userId) {
        return userAuthRepository.findPhone(userId);
    }

    @Override
    public boolean hasAdminRole(long userId) {
        return userAuthRepository.hasAdminRole(userId);
    }

    @Override
    public List<String> listRoleCodes(long userId) {
        return userAuthRepository.listRoleCodes(userId);
    }

    @Override
    public List<String> listPermCodes(long userId) {
        return userAuthRepository.listPermCodes(userId);
    }
}
