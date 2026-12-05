package com.nagabolkka.backend.domain.piece.repository;

import com.nagabolkka.backend.domain.piece.entity.Piece;
import com.nagabolkka.backend.domain.piece.entity.PieceType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PieceRepository extends JpaRepository<Piece, Long> {

    // 시드 : 지역 · 칸으로 찾기
    Optional<Piece> findByRegionIdAndSlotNo(Long regionId, Integer slotNo);

    // 쉼의 조각 (1계단 5칸 · REFLECTION) — 시드에 1개뿐
    Optional<Piece> findFirstByType(PieceType type);

    // 섬 미리보기 : 한 지역의 도장 5칸 (칸 순서)
    List<Piece> findByRegionIdOrderBySlotNoAsc(Long regionId);
}