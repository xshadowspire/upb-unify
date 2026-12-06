package com.upbunify.service;

import com.upbunify.dto.AccountDto;
import com.upbunify.exception.RateLimitExceededException;
import com.upbunify.exception.UnauthorizedException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Contains a set of unit tests for each method in AuthenticationService.
 */
@ExtendWith(MockitoExtension.class)
public class AuthenticationServiceTest {
    @InjectMocks
    private AuthenticationService authenticationService;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private SecurityContext securityContext;
    @Mock
    private Authentication authentication;
    @AfterEach
    public void tearDown() {
        SecurityContextHolder.clearContext();
    }

    /**
     * Get the authenticated credentials for the logging-in user.
     * Expected result: returns an Authentication object equal to mockAuthentication with no errors.
     */
    @Test
    public void testGetAuthentication() {
        SecurityContextHolder.setContext(securityContext);
        AccountDto.LoginRequest mockRequest = new AccountDto.LoginRequest();
        mockRequest.setUsername("test_user");
        mockRequest.setPassword("test_password");

        Authentication mockAuthentication = new UsernamePasswordAuthenticationToken(
                "test_user",
                "test_password"
        );

        when(authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(
                "test_user",
                "test_password"
        ))).thenReturn(mockAuthentication);

        Authentication newAuthentication = authenticationService.getAuthentication(mockRequest);
        assertNotNull(newAuthentication);
        assertEquals(mockAuthentication, newAuthentication);
    }

    /**
     * Ten wrong passwords for the same account (with any letter case), then an eleventh try.
     * Expected result: the eleventh try is refused before the password is even checked.
     */
    @Test
    public void testGetAuthentication_tooManyWrongPasswords() {
        AccountDto.LoginRequest request = new AccountDto.LoginRequest();
        request.setPassword("wrong_password");
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("Bad credentials"));

        for (int i = 0; i < 10; i++) {
            request.setUsername(i % 2 == 0 ? "test_user" : "Test_User");
            assertThrows(BadCredentialsException.class, () -> authenticationService.getAuthentication(request));
        }

        assertThrows(RateLimitExceededException.class, () -> authenticationService.getAuthentication(request));
        verify(authenticationManager, times(10)).authenticate(any());
    }

    // Căutarea după email ignoră spațiile de la capete, deci și contorul: altfel fiecare spațiu în plus aducea încă 10 încercări.
    @Test
    public void testGetAuthentication_spacesAroundTheEmailShareTheLimit() {
        AccountDto.LoginRequest request = new AccountDto.LoginRequest();
        request.setPassword("wrong_password");
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("Bad credentials"));

        request.setUsername("ana@stud.acs.upb.ro");
        for (int i = 0; i < 10; i++) {
            assertThrows(BadCredentialsException.class, () -> authenticationService.getAuthentication(request));
        }

        request.setUsername("  Ana@Stud.ACS.upb.ro ");
        assertThrows(RateLimitExceededException.class, () -> authenticationService.getAuthentication(request));
        verify(authenticationManager, times(10)).authenticate(any());
    }

    /**
     * Get logged-in user's username from the securityContext.
     * Expected result: returns the username with no errors.
     */
    @Test
    public void testCurrentUsernameOrNull() {
        SecurityContextHolder.setContext(securityContext);

        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getName()).thenReturn("test_user");
        when(authentication.getPrincipal()).thenReturn("test_user");
        when(securityContext.getAuthentication()).thenReturn(authentication);

        try (org.mockito.MockedStatic<SecurityContextHolder> mockedSecurityContextHolder = org.mockito.Mockito.mockStatic(SecurityContextHolder.class)) {
            mockedSecurityContextHolder.when(SecurityContextHolder::getContext).thenReturn(securityContext);

            String username = authenticationService.currentUsernameOrNull();

            assertEquals("test_user", username);
        }
    }

    /**
     * Get logged-in user's username (not null) from the securityContext.
     * Expected result: returns the username with no errors.
     */
    @Test
    void requireAuthenticatedUsername_ReturnsUsername_WhenAuthenticated() {
        SecurityContextHolder.setContext(securityContext);

        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getName()).thenReturn("test_user");
        when(authentication.getPrincipal()).thenReturn("test_user");
        when(securityContext.getAuthentication()).thenReturn(authentication);

        try (org.mockito.MockedStatic<SecurityContextHolder> mockedSecurityContextHolder = org.mockito.Mockito.mockStatic(SecurityContextHolder.class)) {
            mockedSecurityContextHolder.when(SecurityContextHolder::getContext).thenReturn(securityContext);

            String username = authenticationService.requireAuthenticatedUsername();

            assertEquals("test_user", username);
        }
    }

    /**
     * Get logged-in user's username (null) from the securityContext.
     * Expected result: throws an Unauthorized exception.
     */
    @Test
    void requireAuthenticatedUsername_ThrowsException_WhenNotAuthenticated() {
        SecurityContextHolder.setContext(securityContext);


        when(authentication.isAuthenticated()).thenReturn(false);
        when(securityContext.getAuthentication()).thenReturn(authentication);

        try (org.mockito.MockedStatic<SecurityContextHolder> mockedSecurityContextHolder = org.mockito.Mockito.mockStatic(SecurityContextHolder.class)) {
            mockedSecurityContextHolder.when(SecurityContextHolder::getContext).thenReturn(securityContext);

            UnauthorizedException exception = assertThrows(
                    UnauthorizedException.class,
                    () -> authenticationService.requireAuthenticatedUsername()
            );

            assertEquals("User not authenticated", exception.getMessage());
        }
    }
}
