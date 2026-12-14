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

import java.util.Locale;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final AccountRepository accountRepository;
    private static final Logger LOGGER = LoggerFactory.getLogger(CustomUserDetailsService.class);

    public CustomUserDetailsService(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        // Login cu username sau email: un username nu poate conține „@”. Înregistrarea tratează Ana_Pop
        // și ana_pop ca același nume (V3), deci și login-ul: tastatura telefonului face des prima literă mare.
        Account account = (username.contains("@")
                ? accountRepository.findByEmail(username.trim().toLowerCase(Locale.ROOT))
                : accountRepository.findByUsernameIgnoreCase(username))
                .orElseThrow(() -> {
                    LOGGER.warn(
                            "User not found with username: {}", username);
                    return new UsernameNotFoundException("User not found with username: " + username);
                });

        if (account.isDeleted()) {
            LOGGER.warn("Login attempt on a deleted account: {}", username);
            throw new DisabledException("This account is deleted.");
        }
        // Fără log aici: metoda rulează la fiecare cerere cu token (clopoțelul întreabă la 30 s) și ar îneca avertismentele.
        return new com.upbunify.model.CustomUserDetails(account);
    }
}
