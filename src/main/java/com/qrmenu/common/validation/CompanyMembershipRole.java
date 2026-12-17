package com.qrmenu.common.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Documented
@Constraint(validatedBy = CompanyMembershipRoleValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.TYPE_USE})
@Retention(RetentionPolicy.RUNTIME)
public @interface CompanyMembershipRole {
    String message() default "Role must be COMPANY_ADMIN or COMPANY_USER";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
