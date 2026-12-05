package com.nagabolkka.backend.domain.region.service;

import com.nagabolkka.backend.domain.mission.entity.Mission;
import com.nagabolkka.backend.domain.mission.repository.MissionRepository;
import com.nagabolkka.backend.domain.piece.entity.Piece;
import com.nagabolkka.backend.domain.piece.repository.PieceAcquisitionRepository;
import com.nagabolkka.backend.domain.piece.repository.PieceRepository;
import com.nagabolkka.backend.domain.region.dto.IslandPreviewResponse;
import com.nagabolkka.backend.domain.region.dto.IslandPreviewResponse.MissionItem;
import com.nagabolkka.backend.domain.region.dto.IslandPreviewResponse.StampItem;
import com.nagabolkka.backend.domain.region.dto.IslandPreviewResponse.UnlockFrom;
import com.nagabolkka.backend.domain.region.entity.RegionStatus;
import com.nagabolkka.backend.domain.region.entity.UserRegion;
import com.nagabolkka.backend.domain.region.repository.UserRegionRepository;
import com.nagabolkka.backend.domain.user.entity.User;
import com.nagabolkka.backend.domain.user.repository.UserRepository;
import com.nagabolkka.backend.global.common.Difficulty;
import com.nagabolkka.backend.global.exception.CustomException;
import com.nagabolkka.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

// 마음 군도 섬 미리보기 : 섬 상태 · 열리는 조건 · 난이도별 대표 미션 · 도장 5칸 (조회만)
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class IslandPreviewService {

    private static final int LIGHTS = 5;

    private final UserRepository userRepository;
    private final UserRegionRepository userRegionRepository;
    private final MissionRepository missionRepository;
    private final PieceRepository pieceRepository;
    private final PieceAcquisitionRepository pieceAcquisitionRepository;

    public IslandPreviewResponse getPreview(Long userId, int stageNo) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(ErrorCode.UNAUTHORIZED));
        if (!user.isOnboardingCompleted()) {
            throw new CustomException(ErrorCode.ONBOARDING_REQUIRED);
        }

        // 내 섬 5개 (계단 순서) → 누른 섬 · 바로 앞 섬
        List<UserRegion> userRegions = userRegionRepository.findByUserIdOrderByRegionStageNoAsc(userId);
        UserRegion target = findByStage(userRegions, stageNo)
                .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND)); // 1 ~ 5 밖
        Long regionId = target.getRegion().getId();
        boolean current = Objects.equals(user.getCurrentRegion().getId(), regionId);
        boolean locked = target.getStatus() == RegionStatus.LOCKED;

        // 잠긴 섬 : 바로 앞 섬의 불빛 (앞 섬도 잠겨 있으면 0)
        UnlockFrom unlockFrom = locked
                ? findByStage(userRegions, stageNo - 1)
                .map(prev -> new UnlockFrom(stageNo - 1, lightsOf(prev)))
                .orElse(null)
                : null;

        Set<Long> foundPieceIds = new HashSet<>(pieceAcquisitionRepository.findFoundPieceIds(userId));

        // 탑승권 예시 : 활성 일반 미션 중 난이도마다 id 가장 작은 것 (빗소리 전용 제외)
        List<Mission> candidates = missionRepository.findActiveByRegionIds(List.of(regionId)).stream()
                .filter(mission -> !mission.isPlaceMission() && !mission.isRainyOnly())
                .toList();
        List<MissionItem> missions = Arrays.stream(Difficulty.values())
                .map(difficulty -> candidates.stream()
                        .filter(mission -> mission.getDifficulty() == difficulty)
                        .min(Comparator.comparing(Mission::getId)))
                .flatMap(Optional::stream)
                .map(mission -> MissionItem.of(mission, foundPieceIds.contains(mission.getRewardPiece().getId())))
                .toList();

        // 도장 5칸 : 잠긴 섬은 이름 숨김
        List<StampItem> stamps = pieceRepository.findByRegionIdOrderBySlotNoAsc(regionId).stream()
                .map(piece -> StampItem.of(piece, foundPieceIds.contains(piece.getId()), locked))
                .toList();
        int foundCount = (int) stamps.stream().filter(StampItem::found).count();

        return new IslandPreviewResponse(stageNo, target.getRegion().getRealLabel(), target.getStatus(), current,
                target.getRestoration(), unlockFrom, missions, stamps, foundCount);
    }

    private static Optional<UserRegion> findByStage(List<UserRegion> userRegions, int stageNo) {
        return userRegions.stream()
                .filter(ur -> ur.getRegion().getStageNo() == stageNo)
                .findFirst();
    }

    // 불빛 0 ~ 5 : 잠긴 섬 0 · 다녀온 섬 5 · 그 밖은 복원도 ÷ 20
    private static int lightsOf(UserRegion userRegion) {
        if (userRegion.getStatus() == RegionStatus.LOCKED) {
            return 0;
        }
        if (userRegion.isPassed()) {
            return LIGHTS;
        }
        return userRegion.getRestoration() / 20;
    }
}