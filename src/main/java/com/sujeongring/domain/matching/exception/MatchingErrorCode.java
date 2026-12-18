package com.sujeongring.domain.matching.exception;

import com.sujeongring.global.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum MatchingErrorCode implements ErrorCode {

    INACTIVE_USER(
            HttpStatus.FORBIDDEN,
            "MATCHING_403_1",
            "활성 사용자만 매칭할 수 있습니다."
    ),

    ONBOARDING_REQUIRED(
            HttpStatus.CONFLICT,
            "MATCHING_409_1",
            "온보딩을 완료해야 매칭할 수 있습니다."
    ),

    NO_CANDIDATE(
            HttpStatus.CONFLICT,
            "MATCHING_409_2",
            "현재 매칭 가능한 사용자가 없습니다."
    );

    private final HttpStatus status;
    private final String code;
    private final String message;
}