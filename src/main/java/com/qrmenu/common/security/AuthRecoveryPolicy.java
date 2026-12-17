package com.qrmenu.common.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Locale;

@Component
public class AuthRecoveryPolicy {

    private static final String FIXED_MVP_CODE = "123456";
    private static final int CODE_UPPER_BOUND = 1_000_000;

    private final boolean fixedCodesConfigured;
    private final boolean nonProductionProfile;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthRecoveryPolicy(
            @Value("${app.auth.recovery.fixed-codes-enabled:false}") boolean fixedCodesConfigured,
            Environment environment
    ) {
        this.fixedCodesConfigured = fixedCodesConfigured;
        this.nonProductionProfile = Arrays.stream(environment.getActiveProfiles())
                .map(profile -> profile.toLowerCase(Locale.ROOT))
                .anyMatch(profile -> profile.equals("mvp") || profile.equals("test"));
    }

    public boolean mayExposeFixedCode() {
        return fixedCodesConfigured && nonProductionProfile;
    }

    public String newVerificationCode() {
        if (mayExposeFixedCode()) {
            return FIXED_MVP_CODE;
        }
        return String.format(Locale.ROOT, "%06d", secureRandom.nextInt(CODE_UPPER_BOUND));
    }
}
