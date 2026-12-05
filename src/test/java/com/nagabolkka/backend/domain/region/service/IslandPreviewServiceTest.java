package com.nagabolkka.backend.domain.region.service;

import com.nagabolkka.backend.domain.district.entity.District;
import com.nagabolkka.backend.domain.goal.entity.Goal;
import com.nagabolkka.backend.domain.mission.entity.Mission;
import com.nagabolkka.backend.domain.mission.repository.MissionRepository;
import com.nagabolkka.backend.domain.piece.entity.Piece;
import com.nagabolkka.backend.domain.piece.entity.PieceType;
import com.nagabolkka.backend.domain.piece.repository.PieceAcquisitionRepository;
import com.nagabolkka.backend.domain.piece.repository.PieceRepository;
import com.nagabolkka.backend.domain.region.dto.IslandPreviewResponse;
import com.nagabolkka.backend.domain.region.dto.IslandPreviewResponse.MissionItem;
import com.nagabolkka.backend.domain.region.dto.IslandPreviewResponse.StampItem;
import com.nagabolkka.backend.domain.region.entity.Region;
import com.nagabolkka.backend.domain.region.entity.RegionStatus;
import com.nagabolkka.backend.domain.region.entity.UserRegion;
import com.nagabolkka.backend.domain.region.repository.UserRegionRepository;
import com.nagabolkka.backend.domain.user.entity.User;
import com.nagabolkka.backend.domain.user.repository.UserRepository;
import com.nagabolkka.backend.global.common.Difficulty;
import com.nagabolkka.backend.global.exception.CustomException;
import com.nagabolkka.backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT) // setUp 공통 given 을 안 쓰는 테스트가 있어서
class IslandPreviewServiceTest {

    private static final Long USER_ID = 1L;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 13, 0);

    @Mock UserRepository userRepository;
    @Mock UserRegionRepository userRegionRepository;
    @Mock MissionRepository missionRepository;
    @Mock PieceRepository pieceRepository;
    @Mock PieceAcquisitionRepository pieceAcquisitionRepository;

    @InjectMocks
    IslandPreviewService islandPreviewService;

    Region stage1;
    Region stage2;
    User user;
    Piece sun;      // 1계단 1칸 (받음)
    Piece morning;  // 1계단 2칸
    Piece walk;     // 2계단 1칸
    Piece drink;    // 2계단 2칸
    Piece rain;     // 2계단 4칸 (빗소리)

    @BeforeEach
    void setUp() {
        stage1 = region(1L, 1, "집 안");
        stage2 = region(2L, 2, "문 앞");

        sun = piece(1L, stage1, 1, "햇살 조각", PieceType.EASY);
        morning = piece(2L, stage1, 2, "아침 조각", PieceType.NORMAL);
        walk = piece(6L, stage2, 1, "첫걸음 조각", PieceType.EASY);
        drink = piece(7L, stage2, 2, "바람 조각", PieceType.NORMAL);
        rain = piece(9L, stage2, 4, "빗방울 조각", PieceType.RAINY);

        user = User.createKakaoUser("홍윤지");
        ReflectionTestUtils.setField(user, "id", USER_ID);
        user.completeOnboarding(3, stage1, Goal.of("JOB", "취업"),
                District.of("성북구", new BigDecimal("37.5894"), new BigDecimal("127.0167"), 61, 127));

        UserRegion active = UserRegion.create(user, stage1, RegionStatus.ACTIVE, NOW);
        ReflectionTestUtils.setField(active, "completedCount", 2); // 불빛 2
        UserRegion locked = UserRegion.create(user, stage2, RegionStatus.LOCKED, null);

        given(userRepository.findById(USER_ID)).willReturn(Optional.of(user));
        given(userRegionRepository.findByUserIdOrderByRegionStageNoAsc(USER_ID)).willReturn(List.of(active, locked));
    }

    private Region region(Long id, int stageNo, String realLabel) {
        Region region = Region.of(stageNo, "지역" + stageNo, realLabel, "조각", "#E8C06A", "a.png", "b.png");
        ReflectionTestUtils.setField(region, "id", id);
        return region;
    }

    private Piece piece(Long id, Region region, int slotNo, String name, PieceType type) {
        Piece piece = Piece.of(region, slotNo, name, type, name + " 복원", name + " 힌트");
        ReflectionTestUtils.setField(piece, "id", id);
        return piece;
    }

    private Mission mission(Long id, Region region, Piece reward, String title, Difficulty difficulty) {
        Mission mission = Mission.of(region, reward, title, "설명", difficulty, false, false, "장소", 10);
        ReflectionTestUtils.setField(mission, "id", id);
        return mission;
    }

    @Test
    @DisplayName("잠긴 섬 : 앞 섬 불빛 · 난이도별 대표 미션 1개씩 · 도장 이름 숨김")
    void lockedIsland() {
        given(pieceAcquisitionRepository.findFoundPieceIds(USER_ID)).willReturn(List.of(sun.getId()));
        given(missionRepository.findActiveByRegionIds(List.of(stage2.getId()))).willReturn(List.of(
                mission(12L, stage2, walk, "집 앞 골목 두 바퀴", Difficulty.EASY),
                mission(11L, stage2, walk, "집 앞 골목 한 바퀴", Difficulty.EASY),     // id 작은 것이 대표
                mission(13L, stage2, drink, "편의점에서 음료 사 오기", Difficulty.NORMAL),
                mission(14L, stage2, rain, "우산 쓰고 현관 앞까지", Difficulty.EASY)  // 빗소리 전용 → 제외
        ));
        given(pieceRepository.findByRegionIdOrderBySlotNoAsc(stage2.getId())).willReturn(List.of(walk, drink, rain));

        IslandPreviewResponse response = islandPreviewService.getPreview(USER_ID, 2);

        assertThat(response.status()).isEqualTo(RegionStatus.LOCKED);
        assertThat(response.current()).isFalse();
        assertThat(response.realLabel()).isEqualTo("문 앞");
        assertThat(response.unlockFrom().stageNo()).isEqualTo(1);
        assertThat(response.unlockFrom().lit()).isEqualTo(2);
        assertThat(response.missions()).extracting(MissionItem::title)
                .containsExactly("집 앞 골목 한 바퀴", "편의점에서 음료 사 오기"); // 도전 미션 없으면 빠짐
        assertThat(response.stamps()).extracting(StampItem::name).containsOnlyNulls();
        assertThat(response.foundCount()).isZero();
    }

    @Test
    @DisplayName("지금 섬 : 열리는 조건 없음 · 받은 도장 이름 · 미션 ✓")
    void currentIsland() {
        given(pieceAcquisitionRepository.findFoundPieceIds(USER_ID)).willReturn(List.of(sun.getId()));
        given(missionRepository.findActiveByRegionIds(List.of(stage1.getId()))).willReturn(List.of(
                mission(1L, stage1, sun, "창문 열고 바깥 공기 3분", Difficulty.EASY),
                mission(2L, stage1, morning, "오전 10시 전에 물 한 잔", Difficulty.NORMAL)
        ));
        given(pieceRepository.findByRegionIdOrderBySlotNoAsc(stage1.getId())).willReturn(List.of(sun, morning));

        IslandPreviewResponse response = islandPreviewService.getPreview(USER_ID, 1);

        assertThat(response.current()).isTrue();
        assertThat(response.restoration()).isEqualTo(40);
        assertThat(response.unlockFrom()).isNull();
        assertThat(response.missions()).extracting(MissionItem::done).containsExactly(true, false);
        assertThat(response.stamps()).extracting(StampItem::name).containsExactly("햇살 조각", null);
        assertThat(response.foundCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("없는 섬 번호 → 404")
    void notFound() {
        assertThatThrownBy(() -> islandPreviewService.getPreview(USER_ID, 9))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    @DisplayName("시작 체크 전 → 409")
    void onboardingRequired() {
        User newUser = User.createKakaoUser("새사용자");
        ReflectionTestUtils.setField(newUser, "id", 2L);
        given(userRepository.findById(2L)).willReturn(Optional.of(newUser));

        assertThatThrownBy(() -> islandPreviewService.getPreview(2L, 1))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ONBOARDING_REQUIRED);
    }
}