package com.nagabolkka.backend.domain.quest.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record CallCrisisResponse(
        @Schema(description = "true 면 앱이 통화를 바로 끊고 도움 받기 화면으로 이동", example = "false")
        boolean crisisDetected
) {
    public static CallCrisisResponse crisis() {
        return new CallCrisisResponse(true);
    }

    public static CallCrisisResponse safe() {
        return new CallCrisisResponse(false);
    }
}