package com.qrmenu.common.validation;

import com.qrmenu.common.enums.UserRole;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class CompanyMembershipRoleValidator
        implements ConstraintValidator<CompanyMembershipRole, UserRole> {

    @Override
    public boolean isValid(UserRole role, ConstraintValidatorContext context) {
        return role == null || role.isCompanyRole();
    }
}
