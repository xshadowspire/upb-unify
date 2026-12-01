package com.upbunify.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.upbunify.model.Account;
import com.upbunify.repository.AccountRepository;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final AccountRepository accountRepository;
    private static final Logger LOGGER = LoggerFactory.getLogger(CustomUserDetailsService.class);

    public CustomUserDetailsService(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        Account account = accountRepository.findByUsername(username)
                .orElseThrow(() -> {
                    LOGGER.warn(
                            "User not found with username: {}", username);
                    return new UsernameNotFoundException("User not found with username: " + username);
                });

        if (account.isDeleted()) {
            LOGGER.warn("Login attempt on a deleted account: {}", username);
            throw new DisabledException("This account is deleted.");
        }
        
        LOGGER.info(
                "User found with username: {}", username);
        
        return new com.upbunify.model.CustomUserDetails(account);
    }
}
