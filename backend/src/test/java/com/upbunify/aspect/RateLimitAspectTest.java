package com.upbunify.aspect;

import com.upbunify.annotation.RateLimit;
import com.upbunify.controller.AuthenticationController;
import com.upbunify.dto.AccountDto;
import com.upbunify.exception.RateLimitExceededException;
import com.upbunify.service.AuthenticationService;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.Signature;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.TimeZone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Folosește limita reală de pe login: o sală întreagă din spatele aceluiași IP trebuie să se poată loga.
 */
public class RateLimitAspectTest {

    @Test
    public void loginLimitFitsALabBehindOneIpAndIsPerIp() throws Throwable {
        RateLimit loginLimit = AuthenticationController.class
                .getMethod("login", AccountDto.LoginRequest.class, TimeZone.class)
                .getAnnotation(RateLimit.class);
        MockHttpServletRequest request = new MockHttpServletRequest();
        RateLimitAspect aspect = new RateLimitAspect(request, new AuthenticationService(null));
        ProceedingJoinPoint login = loginCall();

        request.setRemoteAddr("10.0.0.1");
        for (int i = 0; i < 60; i++) {
            assertEquals("ok", aspect.enforceRateLimit(login, loginLimit));
        }
        assertThrows(RateLimitExceededException.class, () -> aspect.enforceRateLimit(login, loginLimit));

        request.setRemoteAddr("10.0.0.2");
        assertEquals("ok", aspect.enforceRateLimit(login, loginLimit));
    }

    private static ProceedingJoinPoint loginCall() throws Throwable {
        Signature signature = mock(Signature.class);
        when(signature.getName()).thenReturn("login");
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        when(joinPoint.getSignature()).thenReturn(signature);
        when(joinPoint.proceed()).thenReturn("ok");
        return joinPoint;
    }
}
