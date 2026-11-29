package com.nagabolkka.backend.domain.safety.entity;

// 위기 감지 위치
public enum CrisisSource {
    REFLECTION, // 완료 회고
    PRACTICE,   // 연습 메시지
    MANUAL,     // 도움 받기 직접 열기
    CALL        // 루미 동행 통화 (내 말 자막)
}