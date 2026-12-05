package com.nagabolkka.backend.domain.region.dto;

import com.nagabolkka.backend.domain.mission.entity.Mission;
import com.nagabolkka.backend.domain.piece.entity.Piece;
import com.nagabolkka.backend.domain.piece.entity.PieceType;
import com.nagabolkka.backend.domain.region.entity.RegionStatus;
import com.nagabolkka.backend.global.common.Difficulty;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

// 마음 군도 섬 미리보기 시트
public record IslandPreviewResponse(
        @Schema(example = "2") int stageNo,
        @Schema(description = "현실 계단", example = "문 앞") String realLabel,
        @Schema(description = "LOCKED · ACTIVE · COMPLETED · PASSED", example = "LOCKED") RegionStatus status,
        @Schema(description = "지금 머무는 섬인지", example = "false") boolean current,
        @Schema(description = "복원도 0 ~ 100 (불빛 = ÷ 20)", example = "0") int restoration,
        @Schema(description = "잠긴 섬이 열리는 조건 (바로 앞 섬의 불빛) · 잠기지 않은 섬은 null") UnlockFrom unlockFrom,
        @Schema(description = "이 섬의 탑승권 예시 : 쉬움 · 보통 · 도전 1개씩 (최대 3개)") List<MissionItem> missions,
        @Schema(description = "도장 칸 1 ~ 5 · 잠긴 섬은 이름 null") List<StampItem> stamps,
        @Schema(description = "이 섬에서 찾은 도장 칸 수", example = "0") int foundCount
) {

    public record UnlockFrom(
            @Schema(example = "1") int stageNo,
            @Schema(description = "앞 섬의 켜진 불빛 0 ~ 5", example = "2") int lit
    ) {
    }

    public record MissionItem(
            @Schema(example = "EASY") Difficulty difficulty,
            @Schema(example = "집 앞 골목 한 바퀴") String title,
            @Schema(description = "기본 장소 이름 (실제 장소는 배정될 때 찾음)", example = "집 앞 골목") String placeName,
            @Schema(example = "10") int estMinutes,
            @Schema(description = "이 미션의 보상 도장을 이미 받았는지", example = "false") boolean done
    ) {

        public static MissionItem of(Mission mission, boolean done) {
            return new MissionItem(mission.getDifficulty(), mission.getTitle(), mission.getPlaceName(),
                    mission.getEstMinutes(), done);
        }
    }

    public record StampItem(
            @Schema(example = "1") int slotNo,
            @Schema(example = "EASY") PieceType type,
            @Schema(description = "찾은 도장만 이름 · 못 찾았거나 잠긴 섬은 null", example = "햇살 조각") String name,
            @Schema(example = "true") boolean found
    ) {

        public static StampItem of(Piece piece, boolean found, boolean hideName) {
            return new StampItem(piece.getSlotNo(), piece.getType(),
                    found && !hideName ? piece.getName() : null, found);
        }
    }
}