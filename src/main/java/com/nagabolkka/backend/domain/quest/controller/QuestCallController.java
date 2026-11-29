package com.nagabolkka.backend.domain.quest.controller;

import com.nagabolkka.backend.domain.quest.dto.CallCrisisRequest;
import com.nagabolkka.backend.domain.quest.dto.CallCrisisResponse;
import com.nagabolkka.backend.domain.quest.dto.QuestCallResponse;
import com.nagabolkka.backend.domain.quest.service.CallCrisisService;
import com.nagabolkka.backend.domain.quest.service.QuestCallService;
import com.nagabolkka.backend.global.exception.ErrorResponse;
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
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "퀘스트", description = "오늘 퀘스트 배정 · 동작 · 완료")
@RestController
@RequestMapping("/api/quests")
@RequiredArgsConstructor
public class QuestCallController {

    private final QuestCallService questCallService;
    private final CallCrisisService callCrisisService;

    @Operation(summary = "루미 동행 통화 시작",
            description = "외출 중 루미와 이어폰으로 통화할 수 있도록 OpenAI Realtime 임시 키를 돌려줍니다.\n\n"
                    + "- 앱은 `clientSecret` 으로 `https://api.openai.com/v1/realtime/calls` 에 WebRTC 로 **직접** 연결 (음성은 우리 서버를 거치지 않음)\n"
                    + "- 루미에게 오늘 퀘스트 제목 · 목적지 · 닉네임만 전달 (기분 · 회고 등 마음 기록은 보내지 않음)\n"
                    + "- 키는 60초 안에 연결을 시작할 때만 유효 · 통화는 `maxSeconds` (10분) 가 되면 앱이 끊음\n"
                    + "- 녹음 · 자막은 서버에 저장하지 않음\n"
                    + "- 오늘 통화를 스스로 끝냈으면 (`/today/call/end`) 다시 걸 수 없음 → 409 `CALL_ALREADY_USED`")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "임시 키",
                    content = @Content(schema = @Schema(implementation = QuestCallResponse.class))),
            @ApiResponse(responseCode = "404", description = "오늘 퀘스트가 아직 없음",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class), examples =
                    @ExampleObject(name = "NOT_FOUND", value = "{\"code\":\"NOT_FOUND\",\"message\":\"찾을 수 없어요\"}"))),
            @ApiResponse(responseCode = "409", description = "시작 체크 전 · 이미 끝난 퀘스트 · 오늘 통화를 이미 끝냄 · AI 실패",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class), examples = {
                            @ExampleObject(name = "ONBOARDING_REQUIRED", value = "{\"code\":\"ONBOARDING_REQUIRED\",\"message\":\"시작 체크를 먼저 해 주세요\"}"),
                            @ExampleObject(name = "QUEST_ALREADY_DONE", value = "{\"code\":\"QUEST_ALREADY_DONE\",\"message\":\"이미 끝난 퀘스트예요\"}"),
                            @ExampleObject(name = "CALL_ALREADY_USED", value = "{\"code\":\"CALL_ALREADY_USED\",\"message\":\"오늘 루미와의 통화는 이미 마쳤어요\"}"),
                            @ExampleObject(name = "CALL_UNAVAILABLE", value = "{\"code\":\"CALL_UNAVAILABLE\",\"message\":\"지금은 루미와 통화할 수 없어요\"}")
                    }))
    })
    @PostMapping("/today/call")
    public QuestCallResponse startCall(@Parameter(hidden = true) @AuthenticationPrincipal Long userId) {
        return questCallService.start(userId);
    }

    @Operation(summary = "루미 동행 통화 끝",
            description = "사용자가 통화를 스스로 끝냈을 때 (끊고 돌아가기 · 뒤로 가기 · 10분 종료) 부릅니다.\n\n"
                    + "- 오늘 퀘스트에 통화 끝 시각을 남겨 **오늘은 다시 통화할 수 없게** 함\n"
                    + "- 위기 감지 · 연결 실패 · 도움 받기 · 착륙으로 끝난 통화는 부르지 않음 (다시 걸 수 있음)\n"
                    + "- 여러 번 불러도 같은 결과 · 오늘 퀘스트가 없거나 끝났으면 아무것도 하지 않음")
    @ApiResponse(responseCode = "204", description = "기록함 (또는 기록할 것 없음)")
    @PostMapping("/today/call/end")
    public ResponseEntity<Void> endCall(@Parameter(hidden = true) @AuthenticationPrincipal Long userId) {
        questCallService.end(userId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "루미 동행 통화 위기 확인",
            description = "통화 중 내 말 자막 한 문장을 위기 표현 검사에 보냅니다.\n\n"
                    + "- AI 판정 (자체 규칙 + Moderation) → AI 서버가 응답하지 않으면 Spring 규칙으로 다시 검사\n"
                    + "- `crisisDetected: true` 면 앱이 통화를 바로 끊고 도움 받기 화면으로 이동\n"
                    + "- 위기면 `crisis_events` 에 시각만 기록 (source `CALL`, 1분에 1번) · 문장은 저장 · 로그하지 않음")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "검사 결과",
                    content = @Content(schema = @Schema(implementation = CallCrisisResponse.class))),
            @ApiResponse(responseCode = "400", description = "빈 문장 · 300자 초과",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class), examples =
                    @ExampleObject(name = "INVALID_INPUT", value = "{\"code\":\"INVALID_INPUT\",\"message\":\"입력값을 다시 확인해 주세요\"}")))
    })
    @PostMapping("/today/call/crisis")
    public CallCrisisResponse checkCallCrisis(@Parameter(hidden = true) @AuthenticationPrincipal Long userId,
                                              @Valid @RequestBody CallCrisisRequest request) {
        return callCrisisService.check(userId, request.text());
    }
}