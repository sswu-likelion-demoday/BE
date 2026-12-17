package com.sujeongring.domain.auth.exception;


import com.sujeongring.global.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum AuthErrorCode implements ErrorCode {

    // 이메일 인증
    INVALID_VERIFICATION_CODE(
            HttpStatus.BAD_REQUEST,
            "AUTH_INVALID_VERIFICATION_CODE",
            "인증번호가 일치하지 않습니다."
    ),

    VERIFICATION_CODE_EXPIRED(
            HttpStatus.BAD_REQUEST,
            "AUTH_VERIFICATION_CODE_EXPIRED",
            "인증번호가 만료되었습니다."
    ),

    EMAIL_NOT_VERIFIED(
            HttpStatus.BAD_REQUEST,
            "AUTH_EMAIL_NOT_VERIFIED",
            "이메일 인증이 필요합니다."
    ),

    STUDENT_NUMBER_MISMATCH(
            HttpStatus.BAD_REQUEST,
            "AUTH_STUDENT_NUMBER_MISMATCH",
            "이메일과 학번이 일치하지 않습니다."
    ),

    //회원가입
    DUPLICATE_STUDENT_NUMBER(
            HttpStatus.CONFLICT,
            "AUTH_DUPLICATE_STUDENT_NUMBER",
            "이미 가입된 학번입니다."
    ),

    INVALID_EMAIL_DOMAIN(
            HttpStatus.BAD_REQUEST,
            "AUTH_INVALID_EMAIL_DOMAIN",
            "유효한 학교 이메일을 입력해주세요."
    ),

    //로그인
    INVALID_LOGIN_REQUEST(
            HttpStatus.BAD_REQUEST,
            "AUTH_INVALID_LOGIN_REQUEST",
            "학번과 비밀번호를 입력해주세요."
    ),

    INVALID_CREDENTIALS(
            HttpStatus.UNAUTHORIZED,
            "AUTH_INVALID_CREDENTIALS",
            "학번 또는 비밀번호가 올바르지 않습니다."
    ),

    // JWT
    UNAUTHORIZED(
            HttpStatus.UNAUTHORIZED,
            "AUTH_UNAUTHORIZED",
            "인증이 필요합니다."
    ),

    INVALID_ACCESS_TOKEN(
            HttpStatus.UNAUTHORIZED,
            "AUTH_INVALID_ACCESS_TOKEN",
            "유효하지 않은 Access Token입니다."
    ),

    INVALID_REFRESH_TOKEN(
            HttpStatus.UNAUTHORIZED,
            "AUTH_INVALID_REFRESH_TOKEN",
            "유효하지 않은 Refresh Token입니다."
    ),

    EXPIRED_REFRESH_TOKEN(
            HttpStatus.UNAUTHORIZED,
            "AUTH_EXPIRED_REFRESH_TOKEN",
            "만료된 Refresh Token입니다."
    ),

    REFRESH_TOKEN_MISMATCH(
            HttpStatus.UNAUTHORIZED,
            "AUTH_REFRESH_TOKEN_MISMATCH",
            "Refresh Token이 일치하지 않습니다."
    ),

    // 비밀번호 재설정
    USER_NOT_FOUND(
            HttpStatus.NOT_FOUND,
            "AUTH_USER_NOT_FOUND",
            "가입된 사용자를 찾을 수 없습니다."
    ),

    TOO_MANY_REQUESTS(
            HttpStatus.TOO_MANY_REQUESTS,
        "AUTH_TOO_MANY_REQUESTS",
                "요청 횟수를 초과했습니다. 잠시 후 다시 시도해주세요."
    ),

    EMAIL_VERIFICATION_ATTEMPTS_EXCEEDED(
            HttpStatus.TOO_MANY_REQUESTS,
        "AUTH_EMAIL_VERIFICATION_ATTEMPTS_EXCEEDED",
                "인증 실패 횟수를 초과했습니다. 인증번호를 다시 발급해주세요."
    );

    private final HttpStatus status;
    private final String code;
    private final String message;
}