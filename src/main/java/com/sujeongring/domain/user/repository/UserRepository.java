package com.sujeongring.domain.user.repository;

import com.sujeongring.domain.user.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.List;
import java.time.LocalDateTime;

public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByStudentNumber(String studentNumber);

    Optional<User> findByStudentNumber(String studentNumber);

    // 무료 매칭 동시 요청 방지
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.id = :userId")
    Optional<User> findByIdForUpdate(
            @Param("userId") Long userId
    );

    // 일반/사주 매칭 및 저장 직전 재검증에서 동일한 제외 규칙 사용.
    String MATCHABLE = """
            WHERE u.id <> :userId
              AND u.onboardingCompleted = true
              AND u.status = com.sujeongring.domain.user.enums.UserStatus.ACTIVE
              AND NOT EXISTS (
                  SELECT r.id FROM MatchRecommendation r
                  WHERE r.user.id = :userId AND r.candidate.id = u.id
              )
              AND NOT EXISTS (
                  SELECT b.id FROM Block b
                  WHERE (b.blocker.id = :userId AND b.blocked.id = u.id)
                     OR (b.blocked.id = :userId AND b.blocker.id = u.id)
              )
              AND NOT EXISTS (
                  SELECT r.id FROM Relationship r
                  WHERE (r.userA.id = :userId AND r.userB.id = u.id)
                     OR (r.userB.id = :userId AND r.userA.id = u.id)
              )
              AND NOT EXISTS (
                  SELECT mr.id FROM MatchRequest mr
                  WHERE ((mr.sender.id = :userId AND mr.receiver.id = u.id)
                      OR (mr.receiver.id = :userId AND mr.sender.id = u.id))
                    AND (mr.status = com.sujeongring.domain.matching.enums.MatchRequestStatus.REJECTED
                      OR (mr.status = com.sujeongring.domain.matching.enums.MatchRequestStatus.PENDING
                          AND mr.expiresAt > :now))
              )
            """;

    @Query("SELECT u.id FROM User u " + MATCHABLE)
    List<Long> findMatchingCandidateIds(@Param("userId") Long userId,
                                        @Param("now") LocalDateTime now);

    @Query("SELECT COUNT(u.id) FROM User u " + MATCHABLE + " AND u.id = :candidateId")
    long countMatchingCandidate(@Param("userId") Long userId,
                                @Param("candidateId") Long candidateId,
                                @Param("now") LocalDateTime now);
}
