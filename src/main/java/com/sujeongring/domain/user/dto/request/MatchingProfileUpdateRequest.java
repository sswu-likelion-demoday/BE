package com.sujeongring.domain.user.dto.request;

import com.sujeongring.domain.user.enums.*;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(
        description = "매칭 정보 수정 요청. 전달된 항목만 수정합니다."
)
public record MatchingProfileUpdateRequest(

        @Schema(
                description = "MBTI",
                example = "INTJ"
        )
        MbtiType mbti,

        @Schema(
                description = "만남 방식 Enum 목록 (최소 1개, 최대 2개)"
        )
        List<SocialStyleType> socialStyles,

        @Schema(
                description = "관심 카테고리 Enum 목록 (최소 3개, 최대 5개)"
        )
        List<InterestType> interests,

        @Schema(
                description = "취미 Enum 목록 (최소 3개, 최대 5개)"
        )
        List<HobbyType> hobbies,

        @Schema(
                description = "친구 유형 Enum 목록 (최소 1개, 최대 3개)"
        )
        List<FriendType> friendTypes

) {
}