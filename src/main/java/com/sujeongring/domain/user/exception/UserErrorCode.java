
package com.sujeongring.domain.user.exception;

import com.sujeongring.global.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum UserErrorCode implements ErrorCode {

    USER_NOT_FOUND(
            HttpStatus.NOT_FOUND,
            "USER_NOT_FOUND",
            "사용자를 찾을 수 없습니다."
    ),

    ONBOARDING_ALREADY_COMPLETED(
            HttpStatus.CONFLICT,
            "ONBOARDING_ALREADY_COMPLETED",
            "이미 온보딩을 완료한 사용자입니다."
    ),

    ONBOARDING_INVALID_SELECTION(
            HttpStatus.BAD_REQUEST,
            "ONBOARDING_INVALID_SELECTION",
            "온보딩 선택값이 올바르지 않습니다."
    ),

    BLOCK_SELF_NOT_ALLOWED(
            HttpStatus.BAD_REQUEST,
            "BLOCK_SELF_NOT_ALLOWED",
            "자기 자신을 차단할 수 없습니다."
    ),

    BLOCK_ALREADY_EXISTS(
            HttpStatus.CONFLICT,
            "BLOCK_ALREADY_EXISTS",
            "이미 차단한 사용자입니다."
    ),

    BLOCK_NOT_FOUND(
            HttpStatus.NOT_FOUND,
            "BLOCK_NOT_FOUND",
            "해당 사용자를 차단한 기록이 없습니다."
    ),
    INVALID_NICKNAME(
            HttpStatus.BAD_REQUEST,
            "INVALID_NICKNAME",
            "닉네임은 1~30자 이내여야 합니다."
    ),

    INVALID_DEPARTMENT_NAME(
            HttpStatus.BAD_REQUEST,
            "INVALID_DEPARTMENT_NAME",
            "학과명은 1~50자 이내여야 합니다."
    ),

    INVALID_PROFILE_IMAGE_TYPE(
            HttpStatus.BAD_REQUEST,
            "INVALID_PROFILE_IMAGE_TYPE",
            "지원하지 않는 이미지 형식입니다."
    ),

    PROFILE_IMAGE_TOO_LARGE(
            HttpStatus.PAYLOAD_TOO_LARGE,
            "PROFILE_IMAGE_TOO_LARGE",
            "프로필 이미지는 5MB 이하여야 합니다."
    ),

    USER_ALREADY_WITHDRAWN(
            HttpStatus.CONFLICT,
            "USER_ALREADY_WITHDRAWN",
            "이미 탈퇴한 회원입니다."
    );

    private final HttpStatus status;
    private final String code;
    private final String message;
}

