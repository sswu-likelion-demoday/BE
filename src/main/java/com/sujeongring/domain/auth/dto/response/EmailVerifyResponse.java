package com.sujeongring.domain.auth.dto.response;

public record EmailVerifyResponse(
        boolean verified,
        String verificationToken,
        int expiresIn
) {
}