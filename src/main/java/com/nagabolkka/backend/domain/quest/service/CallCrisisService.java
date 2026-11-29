package com.nagabolkka.backend.domain.quest.service;

import com.nagabolkka.backend.domain.quest.dto.CallCrisisResponse;
import com.nagabolkka.backend.domain.safety.entity.CrisisEvent;
import com.nagabolkka.backend.domain.safety.entity.CrisisSource;
import com.nagabolkka.backend.domain.safety.repository.CrisisEventRepository;
import com.nagabolkka.backend.domain.user.entity.User;
import com.nagabolkka.backend.domain.user.repository.UserRepository;
import com.nagabolkka.backend.global.ai.AiClient;
import com.nagabolkka.backend.global.ai.CrisisFallback;
import com.nagabolkka.backend.global.exception.CustomException;
import com.nagabolkka.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;

// 루미 동행 통화 중 위기 확인 : 내 말 자막 한 문장 → AI 판정 (실패하면 Spring 규칙) → 위기면 시각만 기록
// 문장은 저장 · 로그하지 않음. 트랜잭션 없음 (AI 판정을 기다리는 동안 DB 커넥션을 잡지 않음)
@Slf4j
@Service
@RequiredArgsConstructor
public class CallCrisisService {

    // 같은 통화에서 여러 문장이 연달아 걸려도 기록은 1분에 1번
    static final long DUPLICATE_MINUTES = 1;

    private final UserRepository userRepository;
    private final CrisisEventRepository crisisEventRepository;
    private final AiClient aiClient;
    private final CrisisFallback crisisFallback;
    private final Clock clock;

    public CallCrisisResponse check(Long userId, String text) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(ErrorCode.UNAUTHORIZED));

        AiClient.CrisisResult result = aiClient.checkCrisis(text)
                .orElseGet(() -> crisisFallback.check(text));
        if (!result.crisis()) {
            return CallCrisisResponse.safe();
        }

        log.info("통화 위기 감지 method={} ruleId={}", result.method(), result.ruleId()); // 원문은 남기지 않음
        LocalDateTime since = LocalDateTime.now(clock).minusMinutes(DUPLICATE_MINUTES);
        if (!crisisEventRepository.existsByUserIdAndSourceAndCreatedAtAfter(user.getId(), CrisisSource.CALL, since)) {
            crisisEventRepository.save(CrisisEvent.of(user, CrisisSource.CALL));
        }
        return CallCrisisResponse.crisis();
    }
}