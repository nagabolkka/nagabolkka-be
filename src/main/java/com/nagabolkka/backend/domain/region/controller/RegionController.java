package com.nagabolkka.backend.domain.region.controller;

import com.nagabolkka.backend.domain.region.dto.NextRegionRequest;
import com.nagabolkka.backend.domain.region.dto.NextRegionResponse;
import com.nagabolkka.backend.domain.region.service.RegionService;
import com.nagabolkka.backend.global.exception.ErrorResponse;
import com.nagabolkka.backend.domain.region.dto.IslandPreviewResponse;
import com.nagabolkka.backend.domain.region.service.IslandPreviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "지역", description = "다음 지역 제안 응답 · 섬 미리보기")
@RestController
@RequestMapping("/api/regions")
@RequiredArgsConstructor
public class RegionController {

    private final RegionService regionService;
    private final IslandPreviewService islandPreviewService;

    @Operation(summary = "다음 지역 응답",
            description = "현재 지역 복원도가 100% 일 때 홈에 뜨는 다음 지역 제안 (`nextRegionSuggestion`) 에 응답합니다.\n\n"
                    + "- `accept: true` 열어볼게요 → 다음 지역 ACTIVE · 지금 지역 COMPLETED · 현재 지역 변경\n"
                    + "- `accept: false` 지금이 좋아요 → 지금 지역에 머물고 7일 뒤 다시 제안\n\n"
                    + "홈에 제안이 없을 때 (복원도 100% 아님 · 5계단 · 머물기 후 7일 안 지남) 는 409 가 뜨며 오늘 퀘스트는 바뀌지 않아요.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "응답 후 지금 머무는 지역",
                    content = @Content(schema = @Schema(implementation = NextRegionResponse.class))),
            @ApiResponse(responseCode = "400", description = "accept 없음",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class), examples =
                    @ExampleObject(name = "INVALID_INPUT", value = "{\"code\":\"INVALID_INPUT\",\"message\":\"입력값을 다시 확인해 주세요\"}"))),
            @ApiResponse(responseCode = "401", description = "토큰 없음 · 만료",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class), examples = {
                            @ExampleObject(name = "UNAUTHORIZED", value = "{\"code\":\"UNAUTHORIZED\",\"message\":\"다시 로그인해 주세요\"}"),
                            @ExampleObject(name = "AUTH_TOKEN_EXPIRED", value = "{\"code\":\"AUTH_TOKEN_EXPIRED\",\"message\":\"로그인이 만료됐어요\"}")
                    })),
            @ApiResponse(responseCode = "409", description = "제안 중이 아님 · 시작 체크 전",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class), examples = {
                            @ExampleObject(name = "REGION_NOT_SUGGESTED", value = "{\"code\":\"REGION_NOT_SUGGESTED\",\"message\":\"지금은 다음 지역으로 갈 수 없어요\"}"),
                            @ExampleObject(name = "ONBOARDING_REQUIRED", value = "{\"code\":\"ONBOARDING_REQUIRED\",\"message\":\"시작 체크를 먼저 해 주세요\"}")
                    }))
    })
    @PostMapping("/next")
    public NextRegionResponse respondNext(@Parameter(hidden = true) @AuthenticationPrincipal Long userId,
                                          @Valid @RequestBody NextRegionRequest request) {
        return regionService.respondNext(userId, request);
    }

    @Operation(summary = "섬 미리보기",
            description = "마음 군도에서 섬을 누르면 뜨는 미리보기 시트에 쓰입니다.\n\n"
                    + "- `status` · `current` : 섬 상태 · 지금 머무는 섬인지\n"
                    + "- `unlockFrom` : 잠긴 섬만 — 바로 앞 섬의 켜진 불빛 (0 ~ 5)\n"
                    + "- `missions` : 이 섬의 탑승권 예시, 쉬움 · 보통 · 도전 1개씩 (`done` = 그 보상 도장을 이미 받음)\n"
                    + "- `stamps` : 도장 칸 1 ~ 5, 잠긴 섬은 이름이 모두 null\n\n"
                    + "조회만 하며 오늘 퀘스트는 바뀌지 않아요.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "섬 미리보기",
                    content = @Content(schema = @Schema(implementation = IslandPreviewResponse.class))),
            @ApiResponse(responseCode = "401", description = "토큰 없음 · 만료",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class), examples = {
                            @ExampleObject(name = "UNAUTHORIZED", value = "{\"code\":\"UNAUTHORIZED\",\"message\":\"다시 로그인해 주세요\"}"),
                            @ExampleObject(name = "AUTH_TOKEN_EXPIRED", value = "{\"code\":\"AUTH_TOKEN_EXPIRED\",\"message\":\"로그인이 만료됐어요\"}")
                    })),
            @ApiResponse(responseCode = "404", description = "없는 섬 (1 ~ 5 밖)",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class), examples =
                    @ExampleObject(name = "NOT_FOUND", value = "{\"code\":\"NOT_FOUND\",\"message\":\"찾을 수 없어요\"}"))),
            @ApiResponse(responseCode = "409", description = "시작 체크 전",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class), examples =
                    @ExampleObject(name = "ONBOARDING_REQUIRED", value = "{\"code\":\"ONBOARDING_REQUIRED\",\"message\":\"시작 체크를 먼저 해 주세요\"}")))
    })
    @GetMapping("/{stageNo}/preview")
    public IslandPreviewResponse getPreview(@Parameter(hidden = true) @AuthenticationPrincipal Long userId,
                                            @Parameter(description = "섬 번호 1 ~ 5", example = "2") @PathVariable int stageNo) {
        return islandPreviewService.getPreview(userId, stageNo);
    }
}