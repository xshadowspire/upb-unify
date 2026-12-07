package com.upbunify.mapper;

import com.upbunify.dto.AccountDto;
import com.upbunify.model.Account;
import org.springframework.stereotype.Component;

@Component
public class AccountMapper {

    public AccountDto.UserInfo toUserInfo(Account account) {
        AccountDto.UserInfo userInfo = new AccountDto.UserInfo();
        userInfo.setUsername(account.getUsername());
        userInfo.setEmail(account.getEmail());
        return userInfo;
    }

    public AccountDto.AuthResponse toAuthResponse(Account account, String accessToken, String refreshToken) {
        AccountDto.AuthResponse authResponse = new AccountDto.AuthResponse();
        authResponse.setAccessToken(accessToken);
        authResponse.setRefreshToken(refreshToken);
        authResponse.setUser(toUserInfo(account));
        return authResponse;
    }
}
