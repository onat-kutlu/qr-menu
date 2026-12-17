package com.qrmenu.auth;

import com.qrmenu.auth.controller.AuthController;
import com.qrmenu.auth.dto.ChangePasswordRequest;
import com.qrmenu.auth.service.AuthService;
import com.qrmenu.auth.service.UserService;
import com.qrmenu.common.response.ApiResponse;
import com.qrmenu.common.security.AuthRecoveryPolicy;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.Authentication;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthControllerSecurityTest {

    @Mock
    private AuthService authService;
    @Mock
    private UserService userService;
    @Mock
    private AuthRecoveryPolicy authRecoveryPolicy;

    private AuthController controller;

    @BeforeEach
    void setUp() {
        controller = new AuthController(authService, userService, authRecoveryPolicy);
    }

    @Test
    void shouldLogoutTheServerSideSession() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer server-token");

        assertEquals(HttpStatus.OK, controller.logout(request).getStatusCode());
        verify(authService).logout(
                org.mockito.ArgumentMatchers.eq("server-token"),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.isNull());
    }

    @Test
    void shouldNotReturnVerificationCodeOutsideProtectedPolicy() {
        when(authService.generateVerificationCode(7L)).thenReturn("483920");
        when(authRecoveryPolicy.mayExposeFixedCode()).thenReturn(false);

        ApiResponse<String> body = controller.requestVerificationCode(7L).getBody();

        assertNull(body.getData());
        assertEquals("Verification code sent", body.getMessage());
    }

    @Test
    void shouldReturnFixedCodeOnlyInsideExplicitMvpPolicy() {
        when(authService.generateVerificationCode(7L)).thenReturn("123456");
        when(authRecoveryPolicy.mayExposeFixedCode()).thenReturn(true);

        ApiResponse<String> body = controller.requestVerificationCode(7L).getBody();

        assertEquals("123456", body.getData());
    }

    @Test
    void shouldChangePasswordAndRevokeSessionsForAuthenticatedUser() {
        Authentication authentication = org.mockito.Mockito.mock(Authentication.class);
        when(authentication.getName()).thenReturn("11");
        ChangePasswordRequest request = new ChangePasswordRequest("old-password", "new-password");

        assertEquals(HttpStatus.OK, controller.changePassword(request, authentication).getStatusCode());
        verify(userService).changePassword(11L, "old-password", "new-password");
    }
}
