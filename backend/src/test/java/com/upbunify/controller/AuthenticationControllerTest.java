package com.upbunify.controller;

import com.upbunify.config.JwtTokenProvider;
import com.upbunify.dto.AccountDto;
import com.upbunify.mapper.AccountMapper;
import com.upbunify.model.Account;
import com.upbunify.model.CustomUserDetails;
import com.upbunify.service.AccountService;
import com.upbunify.service.AuthenticationService;
import com.upbunify.service.EmailVerificationService;
import com.upbunify.service.RefreshTokenService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contains a set of unit tests for each method in AuthenticationController.
 */
@WebMvcTest(AuthenticationController.class)
@AutoConfigureMockMvc(addFilters = false)
public class AuthenticationControllerTest {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @MockitoBean
    private AccountMapper accountMapper;
    @MockitoBean
    private JwtTokenProvider jwtTokenProvider;
    @MockitoBean
    private AccountService accountService;
    @MockitoBean
    private AuthenticationService authenticationService;
    @MockitoBean
    private UserDetailsService userDetailsService;
    @MockitoBean
    private EmailVerificationService emailVerificationService;
    @MockitoBean
    private RefreshTokenService refreshTokenService;

    /**
     * Login into an existent account.
     * Expected result: returns the mocked AuthResponse with no errors.
     * @throws Exception
     */
    @Test
    public void testLogin() throws Exception {
        AccountDto.LoginRequest request = new AccountDto.LoginRequest();
        request.setUsername("test_user");
        request.setPassword("Test_password1");

        Account mockAccount = new Account();
        mockAccount.setUsername("test_user");
        mockAccount.setPassword("Test_password1");
        mockAccount.setEmailVerifiedAt(Instant.now());
        CustomUserDetails mockUserDetails = new CustomUserDetails(mockAccount);

        Authentication mockAuthentication = mock(Authentication.class);

        AccountDto.UserInfo mockUser = new AccountDto.UserInfo();
        mockUser.setUsername("test_user");
        mockUser.setEmail("test@email.com");

        AccountDto.AuthResponse response = new AccountDto.AuthResponse();
        response.setUser(mockUser);
        response.setAccessToken("mock_token");
        response.setRefreshToken("mock_refresh");

        when(authenticationService.getAuthentication(any(AccountDto.LoginRequest.class)))
                .thenReturn(mockAuthentication);
        when(mockAuthentication.getPrincipal()).thenReturn(mockUserDetails);
        when(jwtTokenProvider.generateToken(any(UserDetails.class))).thenReturn("mock_token");
        when(refreshTokenService.issue(mockAccount)).thenReturn("mock_refresh");
        when(accountMapper.toAuthResponse(mockAccount, "mock_token", "mock_refresh")).thenReturn(response);

        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.username").value("test_user"))
                .andExpect(jsonPath("$.accessToken").value("mock_token"))
                .andExpect(jsonPath("$.refreshToken").value("mock_refresh"));
    }

    /**
     * Get the logged-in user profile from the security context.
     * Expected result: returns the mocked UserProfile with no errors.
     * @throws Exception
     */
    @Test
    public void testGetCurrentUser() throws Exception {
        AccountDto.UserProfile mockUserProfile = new AccountDto.UserProfile();
        mockUserProfile.setUsername("test_user");

        when(authenticationService.requireAuthenticatedUsername()).thenReturn("test_user");
        when(accountService.getCurrentUserProfile("test_user")).thenReturn(mockUserProfile);

        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("test_user"));
    }

    /**
     * Update the logged-in account.
     * Expected result: returns the mocked UserProfile with no errors.
     * @throws Exception
     */
    @Test
    public void testUpdateCurrentUser() throws Exception {
        AccountDto.UpdateUserProfileRequest request = new AccountDto.UpdateUserProfileRequest();
        request.setDisplayName("display_name");
        request.setAvatarUrl("avatarurl.com");

        AccountDto.UserProfile mockUserProfile = new AccountDto.UserProfile();
        mockUserProfile.setUsername("test_user");
        mockUserProfile.setDisplayName("display_name");
        mockUserProfile.setAvatarUrl("avatarurl.com");

        when(authenticationService.requireAuthenticatedUsername()).thenReturn("test_user");
        when(accountService.updateUserProfile("test_user", request)).thenReturn(mockUserProfile);

        mockMvc.perform(put("/api/v1/auth/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("display_name"))
                .andExpect(jsonPath("$.avatarUrl").value("avatarurl.com"));
    }

    /**
     * Delete the logged-in account.
     * Expected result: accountService.deleteAccount() invoked once.
     * @throws Exception
     */
    @Test
    public void testDeleteUser() throws Exception {
        AccountDto.DeleteAccountRequest request = new AccountDto.DeleteAccountRequest();
        request.setPassword("Test_password1");

        when(authenticationService.requireAuthenticatedUsername()).thenReturn("test_user");

        mockMvc.perform(delete("/api/v1/auth/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNoContent());

        verify(accountService, times(1)).deleteAccount("test_user", "Test_password1");
    }

    /**
     * Change the password for the logged-in account.
     * Expected result: accountService.changePassword() invoked once.
     * @throws Exception
     */
    @Test
    public void testChangePassword() throws Exception {
        AccountDto.UpdatePasswordRequest request = new AccountDto.UpdatePasswordRequest();
        request.setCurrentPassword("old_password");
        request.setNewPassword("New_password1");

        when(authenticationService.requireAuthenticatedUsername()).thenReturn("test_user");

        mockMvc.perform(put("/api/v1/auth/me/password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        verify(accountService, times(1)).changePassword("test_user", request);
    }

    /**
     * Register a valid account.
     * Expected result: 201 with the verificationId and the email the code went to, and no token yet.
     * @throws Exception
     */
    @Test
    public void testRegister() throws Exception {
        AccountDto.RegistrationRequest request = new AccountDto.RegistrationRequest();
        request.setUsername("test_user");
        request.setPassword("Test_password1");
        request.setEmail("test@stud.acs.upb.ro");

        Account mockAccount = new Account();
        mockAccount.setUsername("test_user");
        mockAccount.setPassword("Test_password1");
        mockAccount.setEmail("test@stud.acs.upb.ro");
        UUID verificationId = UUID.randomUUID();

        when(accountService.registerAccount(request)).thenReturn(mockAccount);
        when(emailVerificationService.start(mockAccount)).thenReturn(verificationId);

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationId").value(verificationId.toString()))
                .andExpect(jsonPath("$.email").value("test@stud.acs.upb.ro"))
                .andExpect(jsonPath("$.accessToken").doesNotExist());
        verify(jwtTokenProvider, never()).generateToken(any(UserDetails.class));
    }

    /**
     * Log in with the right password before confirming the email.
     * Expected result: 403 EMAIL_NOT_VERIFIED with a verificationId for the /verify page, and no token.
     * @throws Exception
     */
    @Test
    public void testLoginBeforeEmailConfirmed() throws Exception {
        Account account = new Account("new_user", "new@stud.acs.upb.ro", "hash");
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(new CustomUserDetails(account));
        when(authenticationService.getAuthentication(any(AccountDto.LoginRequest.class))).thenReturn(authentication);
        UUID verificationId = UUID.randomUUID();
        when(emailVerificationService.start(account)).thenReturn(verificationId);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"new_user\",\"password\":\"Test_password1\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"))
                .andExpect(jsonPath("$.verificationId").value(verificationId.toString()))
                .andExpect(jsonPath("$.email").value("new@stud.acs.upb.ro"))
                .andExpect(jsonPath("$.accessToken").doesNotExist());
        verify(jwtTokenProvider, never()).generateToken(any(UserDetails.class));
    }
}
