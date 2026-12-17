package com.qrmenu.common.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthRecoveryPolicyTest {

    @Test
    void shouldAllowConfiguredFixedCodeOnlyForMvpOrTestProfiles() {
        MockEnvironment mvp = new MockEnvironment().withProperty("x", "y");
        mvp.setActiveProfiles("mvp");
        MockEnvironment test = new MockEnvironment();
        test.setActiveProfiles("test");
        MockEnvironment production = new MockEnvironment();
        production.setActiveProfiles("prod");

        assertTrue(new AuthRecoveryPolicy(true, mvp).mayExposeFixedCode());
        assertTrue(new AuthRecoveryPolicy(true, test).mayExposeFixedCode());
        assertFalse(new AuthRecoveryPolicy(true, production).mayExposeFixedCode());
        assertFalse(new AuthRecoveryPolicy(false, mvp).mayExposeFixedCode());
    }

    @Test
    void shouldUseFixedVerificationCodeOnlyInExplicitMvpPolicy() {
        MockEnvironment mvp = new MockEnvironment();
        mvp.setActiveProfiles("mvp");
        MockEnvironment production = new MockEnvironment();
        production.setActiveProfiles("prod");

        assertEquals("123456", new AuthRecoveryPolicy(true, mvp).newVerificationCode());
        assertTrue(new AuthRecoveryPolicy(true, production).newVerificationCode().matches("\\d{6}"));
    }
}
