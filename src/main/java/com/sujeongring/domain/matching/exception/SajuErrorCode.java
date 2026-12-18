package com.sujeongring.domain.matching.exception;

import com.sujeongring.global.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum SajuErrorCode implements ErrorCode {

    PROFILE_REQUIRED(
            HttpStatus.BAD_REQUEST,
            "SAJU_400_1",
            "사주 정보가 등록되지 않았습니다."
    ),

    INCOMPLETE_PROFILE(
            HttpStatus.BAD_REQUEST,
            "SAJU_400_2",
            "필수 사주 정보가 등록되지 않았습니다."
    ),

    MATCHING_DISABLED(
            HttpStatus.CONFLICT,
            "SAJU_409_1",
            "사주 매칭이 비활성화되어 있습니다."
    );

    private final HttpStatus status;
    private final String code;
    private final String message;
}