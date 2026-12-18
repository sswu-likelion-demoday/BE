package com.sujeongring.domain.matching.service;

import com.sujeongring.domain.currency.entity.Wallet;
import com.sujeongring.domain.currency.exception.CurrencyErrorCode;
import com.sujeongring.domain.currency.exception.CurrencyException;
import com.sujeongring.domain.currency.repository.WalletRepository;
import com.sujeongring.domain.matching.service.NormalMatching.DailyFreeMatchingService;
import com.sujeongring.domain.matching.enums.MatchingType;
import com.sujeongring.domain.matching.exception.MatchingErrorCode;
import com.sujeongring.domain.matching.exception.SajuErrorCode;
import com.sujeongring.domain.matching.service.NormalMatching.MatchingService;
import com.sujeongring.domain.matching.service.SajuMatching.SajuCalendarService;
import com.sujeongring.domain.matching.service.SajuMatching.SajuCompatibilityCalculator;
import com.sujeongring.domain.relationship.service.RelationshipSlotService;
import com.sujeongring.domain.user.entity.SajuProfile;
import com.sujeongring.domain.user.entity.User;
import com.sujeongring.domain.user.enums.CalendarType;
import com.sujeongring.domain.user.enums.UserStatus;
import com.sujeongring.domain.user.exception.UserErrorCode;
import com.sujeongring.domain.user.repository.SajuProfileRepository;
import com.sujeongring.domain.user.repository.UserRepository;
import com.sujeongring.global.error.exception.BaseException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class MatchingCandidateReader {

    private final UserRepository userRepository;
    private final SajuProfileRepository sajuProfileRepository;
    private final MatchingService matchingService;
    private final RelationshipSlotService relationshipSlotService;
    private final SajuCalendarService sajuCalendarService;
    private final SajuCompatibilityCalculator compatibilityCalculator;
    private final DailyFreeMatchingService dailyFreeMatchingService;
    private final WalletRepository walletRepository;

    // 엔티티를 다음 트랜잭션으로 넘기지 않고 값만 전달한다.
    public record SajuSnapshot(CalendarType calendarType, LocalDate birthDate,
                               LocalTime birthTime, String gapja) {
        public boolean matches(SajuProfile profile) {
            return profile.isMatchingEnabled()
                    && calendarType == profile.getCalendarType()
                    && Objects.equals(birthDate, profile.getBirthDate())
                    && Objects.equals(birthTime, profile.getBirthTime());
        }
    }

    public record Selection(Long candidateId, MatchingType type, Integer matchingScore,
                            Integer compatibilityScore, String introduction,
                            SajuSnapshot requesterSaju, SajuSnapshot candidateSaju) {}

    @Transactional(readOnly = true)
    public Selection selectNormal(Long userId) {
        validateRequester(userId, MatchingType.NORMAL);
        validatePayment(userId);
        List<Long> ids = userRepository.findMatchingCandidateIds(userId, LocalDateTime.now());
        if (ids.isEmpty()) {
            throw new IllegalStateException("현재 매칭 가능한 사용자가 없습니다.");
        }
        Map<Long, Integer> scores = matchingService.scoreCandidates(userId, ids);
        Long selectedId = ids.stream()
                .max(Comparator.comparingInt((Long id) -> scores.getOrDefault(id, 0))
                        .thenComparing(Comparator.reverseOrder()))
                .orElseThrow();

        return new Selection(selectedId, MatchingType.NORMAL,
                scores.getOrDefault(selectedId, 0), null,
                matchingService.generateMatchingReason(userId, selectedId), null, null);
    }

    @Transactional(readOnly = true)
    public Selection selectSaju(Long userId) {
        validateRequester(userId, MatchingType.SAJU);
        SajuProfile myProfile = sajuProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new BaseException(SajuErrorCode.PROFILE_REQUIRED));
        if (!myProfile.isMatchingEnabled()) {
            throw new BaseException(SajuErrorCode.MATCHING_DISABLED);
        }
        if (myProfile.getBirthDate() == null || myProfile.getCalendarType() == null) {
            throw new BaseException(SajuErrorCode.INCOMPLETE_PROFILE);
        }
        validatePayment(userId);
        SajuSnapshot mySnapshot = snapshot(myProfile);
        List<SajuProfileRepository.CandidateProfile> candidates =
                sajuProfileRepository.findMatchingProfiles(userId, LocalDateTime.now());

        Long bestId = null;
        int bestScore = Integer.MIN_VALUE;
        SajuSnapshot bestSnapshot = null;
        for (SajuProfileRepository.CandidateProfile candidate : candidates) {
            SajuSnapshot current = snapshot(candidate.getProfile());
            int score = compatibilityCalculator.calculate(mySnapshot.gapja(), current.gapja());
            Long id = candidate.getUserId();
            if (bestId == null || score > bestScore || (score == bestScore && id < bestId)) {
                bestId = id;
                bestScore = score;
                bestSnapshot = current;
            }
        }

        if (bestId == null) {
            throw new BaseException(MatchingErrorCode.NO_CANDIDATE,
                    "현재 사주 매칭 가능한 사용자가 없습니다.");
        }

        return new Selection(bestId, MatchingType.SAJU, null, bestScore,
                "사주 궁합을 바탕으로 추천드려요", mySnapshot, bestSnapshot);
    }

    // 비싼 후보 계산 전에 실패할 요청을 거른다. 최종 차감 판단에는 사용하지 않는다.
    private void validatePayment(Long userId) {
        if (dailyFreeMatchingService.getStatus(userId).weeklyMatching().remaining() <= 0) {
            Wallet wallet = walletRepository.findByUserId(userId)
                    .orElseThrow(() -> new CurrencyException(CurrencyErrorCode.WALLET_NOT_FOUND));
            if (wallet.getBalance() < 30) {
                throw new CurrencyException(CurrencyErrorCode.INSUFFICIENT_CURRENCY_BALANCE);
            }
        }
    }

    private SajuSnapshot snapshot(SajuProfile profile) {
        String gapja = profile.hasCachedGapja()
                ? profile.getSajuData() : calculateGapjaSafely(profile);
        return new SajuSnapshot(profile.getCalendarType(), profile.getBirthDate(),
                profile.getBirthTime(), gapja);
    }

    private void validateRequester(Long userId, MatchingType type) {
        User requester = userRepository.findById(userId).orElseThrow(() ->
                type == MatchingType.SAJU
                        ? new BaseException(UserErrorCode.USER_NOT_FOUND)
                        : new IllegalArgumentException("사용자를 찾을 수 없습니다."));
        validateUser(requester, type);
        relationshipSlotService.validateAvailableSlot(userId);
    }

    static void validateUser(User user, MatchingType type) {
        if (user.getStatus() != UserStatus.ACTIVE) {
            if (type == MatchingType.SAJU) {
                throw new BaseException(MatchingErrorCode.INACTIVE_USER);
            }
            throw new IllegalStateException("활성 사용자만 매칭할 수 있습니다.");
        }
        if (!user.isOnboardingCompleted()) {
            if (type == MatchingType.SAJU) {
                throw new BaseException(MatchingErrorCode.ONBOARDING_REQUIRED);
            }
            throw new IllegalStateException("온보딩을 완료해야 매칭할 수 있습니다.");
        }
    }

    // 기존 달력 라이브러리 인스턴스가 공유되는 경우를 대비해 계산 호출만 직렬화.
    private String calculateGapjaSafely(SajuProfile profile) {
        synchronized (sajuCalendarService) {
            return sajuCalendarService.calculateGapja(profile);
        }
    }
}
