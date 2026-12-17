package com.sujeongring.domain.user.repository;

import com.sujeongring.domain.user.entity.SajuProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.List;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;

public interface SajuProfileRepository extends JpaRepository<SajuProfile, Long> {

    Optional<SajuProfile> findByUserId(Long userId);

    boolean existsByUserId(Long userId);

    interface CandidateProfile {
        Long getUserId();
        SajuProfile getProfile();
    }

    // 후보 조건과 사주 설정을 한 쿼리에서 필터링한다.
    @Query("SELECT u.id AS userId, p AS profile FROM SajuProfile p JOIN p.user u "
            + UserRepository.MATCHABLE + """
              AND p.matchingEnabled = true
              AND p.calendarType IS NOT NULL
              AND p.birthDate IS NOT NULL
            """)
    List<CandidateProfile> findMatchingProfiles(@Param("userId") Long userId,
                                                @Param("now") LocalDateTime now);

    @Query("""
            SELECT p.user.id FROM SajuProfile p
            WHERE p.user.id > :afterUserId
              AND p.matchingEnabled = true
              AND p.calendarType IS NOT NULL
              AND p.birthDate IS NOT NULL
              AND (p.sajuData IS NULL OR p.sajuData = '')
            ORDER BY p.user.id
            """)
    List<Long> findUncachedUserIdsAfter(@Param("afterUserId") Long afterUserId,
                                        Pageable pageable);
}
