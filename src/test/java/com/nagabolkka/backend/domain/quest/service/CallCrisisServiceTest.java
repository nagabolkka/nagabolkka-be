package com.nagabolkka.backend.domain.quest.service;

import com.nagabolkka.backend.domain.quest.dto.CallCrisisResponse;
import com.nagabolkka.backend.domain.safety.entity.CrisisEvent;
import com.nagabolkka.backend.domain.safety.entity.CrisisSource;
import com.nagabolkka.backend.domain.safety.repository.CrisisEventRepository;
import com.nagabolkka.backend.domain.user.entity.User;
import com.nagabolkka.backend.domain.user.repository.UserRepository;
import com.nagabolkka.backend.global.ai.AiClient;
import com.nagabolkka.backend.global.ai.AiClient.CrisisResult;
import com.nagabolkka.backend.global.ai.CrisisFallback;
import com.nagabolkka.backend.global.exception.CustomException;
import com.nagabolkka.backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class CallCrisisServiceTest {

    private static final Long USER_ID = 1L;
    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-28T01:00:00Z"), KST); // 10:00 KST
    private static final LocalDateTime ONE_MINUTE_AGO = LocalDateTime.of(2026, 11, 28, 9, 59);

    @Mock UserRepository userRepository;
    @Mock CrisisEventRepository crisisEventRepository;
    @Mock AiClient aiClient;

    CallCrisisService service;
    User user;

    @BeforeEach
    void setUp() {
        // 규칙 검사는 실제 클래스로 (AI 서버가 응답하지 않을 때)
        service = new CallCrisisService(userRepository, crisisEventRepository, aiClient, new CrisisFallback(), CLOCK);
        user = mock(User.class);
    }

    private void givenUser() {
        given(userRepository.findById(USER_ID)).willReturn(Optional.of(user));
    }

    @Test
    @DisplayName("AI 가 위기로 판정 → crisisDetected true · CALL 로 시각만 기록")
    void crisisByAi() {
        givenUser();
        given(user.getId()).willReturn(USER_ID);
        given(aiClient.checkCrisis("그냥 다 끝내고 싶어"))
                .willReturn(Optional.of(new CrisisResult(true, "MODERATION", null, "self-harm")));
        given(crisisEventRepository.existsByUserIdAndSourceAndCreatedAtAfter(USER_ID, CrisisSource.CALL, ONE_MINUTE_AGO))
                .willReturn(false);

        CallCrisisResponse response = service.check(USER_ID, "그냥 다 끝내고 싶어");

        assertThat(response.crisisDetected()).isTrue();
        then(crisisEventRepository).should().save(any(CrisisEvent.class));
    }

    @Test
    @DisplayName("AI 서버가 응답하지 않으면 Spring 규칙으로 다시 검사 → 위기")
    void crisisByFallback() {
        givenUser();
        given(user.getId()).willReturn(USER_ID);
        given(aiClient.checkCrisis(any())).willReturn(Optional.empty());
        given(crisisEventRepository.existsByUserIdAndSourceAndCreatedAtAfter(USER_ID, CrisisSource.CALL, ONE_MINUTE_AGO))
                .willReturn(false);

        CallCrisisResponse response = service.check(USER_ID, "오늘은 진짜 죽고 싶다");

        assertThat(response.crisisDetected()).isTrue();
        then(crisisEventRepository).should().save(any(CrisisEvent.class));
    }

    @Test
    @DisplayName("위기 아님 → crisisDetected false · 기록 안 함")
    void safe() {
        givenUser();
        given(aiClient.checkCrisis("지금 공원 입구예요"))
                .willReturn(Optional.of(new CrisisResult(false, null, null, null)));

        CallCrisisResponse response = service.check(USER_ID, "지금 공원 입구예요");

        assertThat(response.crisisDetected()).isFalse();
        then(crisisEventRepository).shouldHaveNoInteractions();
    }

    @Test
    @DisplayName("1분 안에 이미 기록했으면 또 저장하지 않음 (응답은 위기)")
    void duplicate() {
        givenUser();
        given(user.getId()).willReturn(USER_ID);
        given(aiClient.checkCrisis(any()))
                .willReturn(Optional.of(new CrisisResult(true, "RULE", "H01", null)));
        given(crisisEventRepository.existsByUserIdAndSourceAndCreatedAtAfter(USER_ID, CrisisSource.CALL, ONE_MINUTE_AGO))
                .willReturn(true);

        CallCrisisResponse response = service.check(USER_ID, "죽고 싶어");

        assertThat(response.crisisDetected()).isTrue();
        then(crisisEventRepository).should(never()).save(any());
    }

    @Test
    @DisplayName("없는 사용자 → 401 UNAUTHORIZED (검사 안 함)")
    void noUser() {
        given(userRepository.findById(USER_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.check(USER_ID, "안녕"))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.UNAUTHORIZED);
        then(aiClient).shouldHaveNoInteractions();
    }
}