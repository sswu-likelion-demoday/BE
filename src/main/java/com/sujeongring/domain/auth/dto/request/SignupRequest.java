package com.sujeongring.domain.auth.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record SignupRequest(

        @NotBlank(message = "이메일은 필수입니다.")
        @Email(message = "올바른 이메일 형식이 아닙니다.")
        String email,

        @NotBlank(message = "학번은 필수입니다.")
        String studentNumber,

        @NotBlank(message = "비밀번호는 필수입니다.")
        String password,

        @NotBlank(message = "이름은 필수입니다.")
        String name,

        @NotBlank(message = "닉네임은 필수입니다.")
        String nickname,

        @NotBlank(message = "학과는 필수입니다.")
        String departmentName,

        @NotBlank(message = "연락 수단은 필수입니다.")
        String contact,

        @NotBlank(message = "이메일 인증 토큰은 필수입니다.")
        @Pattern(regexp = "^[a-f0-9]{64}$")
                String verificationToken
) {
}