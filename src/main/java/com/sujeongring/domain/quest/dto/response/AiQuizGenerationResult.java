package com.sujeongring.domain.quest.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

//스웨거 스키마 이름 충돌이 일어나 프론트가 연동에 어려움이 있어 추가했습니다
public record AiQuizGenerationResult(
        String question,
        List<Option> options,
        int correctOption
) {
    @Schema(name = "AiQuizGenerationOption")
    public record Option(
            int optionId,
            String content
    ) {
    }
}
