package com.nagabolkka.backend.domain.quest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// 통화 중 내 말 자막 한 문장 (검사만 하고 저장 · 로그 안 함)
public record CallCrisisRequest(
        @Schema(description = "통화 중 내 말 자막 한 문장 (최대 300자 · 저장하지 않음)", example = "오늘은 그냥 다 그만두고 싶어요")
        @NotBlank @Size(max = 300)
        String text
) {
}