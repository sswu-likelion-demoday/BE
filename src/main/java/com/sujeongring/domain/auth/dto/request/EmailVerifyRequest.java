package com.sujeongring.domain.auth.dto.request;

import com.sujeongring.domain.auth.enums.EmailVerificationPurpose;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record EmailVerifyRequest(

        @NotBlank
        @Email
        String email,

        @NotBlank
        @Pattern(regexp = "^[0-9]{6}$")
        String verificationCode,

        @NotNull
        EmailVerificationPurpose purpose
) {
}