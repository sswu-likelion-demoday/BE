package com.sujeongring.domain.matching.service.SajuMatching;

import com.sujeongring.domain.currency.entity.CurrencyTransaction;
import com.sujeongring.domain.currency.entity.Wallet;
import com.sujeongring.domain.currency.enums.CurrencyReason;
import com.sujeongring.domain.currency.enums.CurrencyTransactionType;
import com.sujeongring.domain.currency.exception.CurrencyErrorCode;
import com.sujeongring.domain.currency.exception.CurrencyException;
import com.sujeongring.domain.currency.repository.CurrencyTransactionRepository;
import com.sujeongring.domain.currency.repository.WalletRepository;

import com.sujeongring.domain.matching.entity.MatchRecommendation;
import com.sujeongring.domain.matching.entity.MatchRequest;
import com.sujeongring.domain.matching.entity.MatchUsage;
import com.sujeongring.domain.matching.enums.MatchRequestStatus;
import com.sujeongring.domain.matching.enums.MatchUsageType;
import com.sujeongring.domain.matching.enums.MatchingType;
import com.sujeongring.domain.matching.exception.MatchingErrorCode;
import com.sujeongring.domain.matching.exception.SajuErrorCode;
import com.sujeongring.domain.matching.repository.MatchRecommendationRepository;
import com.sujeongring.domain.matching.repository.MatchRequestRepository;
import com.sujeongring.domain.matching.repository.MatchUsageRepository;
import com.sujeongring.domain.matching.service.NormalMatching.DailyFreeMatchingService;

import com.sujeongring.domain.relationship.repository.RelationshipRepository;
import com.sujeongring.domain.relationship.service.RelationshipSlotService;
import com.sujeongring.domain.user.entity.SajuProfile;
import com.sujeongring.domain.user.entity.User;
import com.sujeongring.domain.user.enums.UserStatus;
import com.sujeongring.domain.user.exception.UserErrorCode;
import com.sujeongring.domain.user.repository.BlockRepository;
import com.sujeongring.domain.user.repository.SajuProfileRepository;
import com.sujeongring.domain.user.repository.UserRepository;

import com.sujeongring.global.error.exception.BaseException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SajuMatchingService {

    private static final int PAID_MATCH_COST = 30;

    private final UserRepository userRepository;
    private final SajuProfileRepository sajuProfileRepository;
    private final MatchRecommendationRepository recommendationRepository;
    private final MatchUsageRepository matchUsageRepository;
    private final MatchRequestRepository matchRequestRepository;

    private final DailyFreeMatchingService dailyFreeMatchingService;
    private final RelationshipSlotService relationshipSlotService;

    private final WalletRepository walletRepository;
    private final CurrencyTransactionRepository currencyTransactionRepository;

    private final BlockRepository blockRepository;
    private final RelationshipRepository relationshipRepository;

    private final SajuCalendarService sajuCalendarService;
    private final SajuCompatibilityCalculator compatibilityCalculator;

    @Transactional
    public MatchRecommendation matchSaju(Long userId) {
        //사용자 검증
        User requester = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() ->
                        new BaseException(UserErrorCode.USER_NOT_FOUND)
                );


        if (requester.getStatus() != UserStatus.ACTIVE) {
            throw new BaseException(
                    MatchingErrorCode.INACTIVE_USER
            );
        }

        if (!requester.isOnboardingCompleted()) {
            throw new BaseException(
                    MatchingErrorCode.ONBOARDING_REQUIRED
            );
        }

        relationshipSlotService.validateAvailableSlot(userId);

        //사주 프로필 조회
        SajuProfile myProfile = sajuProfileRepository
                .findByUserId(userId)
                .orElseThrow(() ->
                        new BaseException(SajuErrorCode.PROFILE_REQUIRED)
                );

        if (!myProfile.isMatchingEnabled()) {
            throw new BaseException(
                    SajuErrorCode.MATCHING_DISABLED
            );
        }

        // 사주 매칭 활성화 여부 검증
        if (!myProfile.isMatchingEnabled()) {
            throw new BaseException(
                    SajuErrorCode.MATCHING_DISABLED
            );
        }

        // 필수 사주 정보 검증
        if (myProfile.getCalendarType() == null
                || myProfile.getBirthDate() == null) {
            throw new BaseException(
                    SajuErrorCode.INCOMPLETE_PROFILE
            );
        }

        // 무료 매칭 횟수 확인
        boolean hasFreeMatch = dailyFreeMatchingService
                .getStatus(userId)
                .weeklyMatching()
                .remaining() > 0;

        Wallet wallet = null;

        if (!hasFreeMatch) {
            wallet = walletRepository.findByUserIdForUpdate(userId)
                    .orElseThrow(() ->
                            new CurrencyException(CurrencyErrorCode.WALLET_NOT_FOUND)
                    );

            if (wallet.getBalance() < PAID_MATCH_COST) {
                throw new CurrencyException(CurrencyErrorCode.INSUFFICIENT_CURRENCY_BALANCE);
            }
        }

        // 이전에 추천받은 후보 제외
        Set<Long> previousCandidateIds =
                recommendationRepository
                        .findAllByUserIdOrderByCreatedAtDesc(userId)
                        .stream()
                        .map(r -> r.getCandidate().getId())
                        .collect(Collectors.toSet());

        // 양방향 차단 사용자 제외
        Set<Long> blockedUserIds = blockRepository
                .findAllByBlockerIdOrBlockedId(userId, userId)
                .stream()
                .map(block -> {
                    Long blockerId = block.getBlocker().getId();

                    return blockerId.equals(userId)
                            ? block.getBlocked().getId()
                            : blockerId;
                })
                .collect(Collectors.toSet());

        // 나와 관계 이력이 있는 사용자(ACTIVE/COMPLETED/ENDED) 제외
        Set<Long> relationshipExcludedUserIds = relationshipRepository
                .findAllByUserAIdOrUserBId(userId, userId)
                .stream()
                .map(relationship -> {
                    Long userAId = relationship.getUserA().getId();

                    if (userAId.equals(userId)) {
                        return relationship.getUserB().getId();
                    }
                    return userAId;
                })
                .collect(Collectors.toSet());

        LocalDateTime now = LocalDateTime.now();

        // 나와 PENDING 요청이 있는 사용자 제외 (보낸/받은 요청 모두)
        Set<Long> pendingRequestUserIds = java.util.stream.Stream.concat(
                        matchRequestRepository
                                .findAllActivePendingBySenderIdOrderByCreatedAtDesc(
                                        userId,
                                        MatchRequestStatus.PENDING,
                                        now
                                )
                                .stream(),
                        matchRequestRepository
                                .findAllActivePendingByReceiverIdOrderByCreatedAtDesc(
                                        userId,
                                        MatchRequestStatus.PENDING,
                                        now
                                )
                                .stream()
                )
                .map(request -> getCounterpartUserId(request, userId))
                .collect(Collectors.toSet());

        // 나와 REJECTED 이력이 있는 사용자는 재추천 제외
        Set<Long> rejectedRequestUserIds = java.util.stream.Stream.concat(
                        matchRequestRepository
                                .findAllBySenderIdAndStatusOrderByCreatedAtDesc(
                                        userId,
                                        MatchRequestStatus.REJECTED
                                )
                                .stream(),
                        matchRequestRepository
                                .findAllByReceiverIdAndStatusOrderByCreatedAtDesc(
                                        userId,
                                        MatchRequestStatus.REJECTED
                                )
                                .stream()
                )
                .map(request -> getCounterpartUserId(request, userId))
                .collect(Collectors.toSet());

        // 매칭 가능한 사용자 필터링
        List<User> candidates = userRepository.findAll()
                .stream()
                .filter(user -> !user.getId().equals(userId))
                .filter(User::isOnboardingCompleted)
                .filter(user -> user.getStatus() == UserStatus.ACTIVE)
                .filter(user -> !previousCandidateIds.contains(user.getId()))
                .filter(user -> !blockedUserIds.contains(user.getId()))
                .filter(user -> !relationshipExcludedUserIds.contains(user.getId()))
                .filter(user -> !pendingRequestUserIds.contains(user.getId()))
                .filter(user -> !rejectedRequestUserIds.contains(user.getId()))

                .filter(user ->
                        sajuProfileRepository.findByUserId(user.getId())
                                .map(profile ->
                                        profile.isMatchingEnabled()
                                                && profile.getCalendarType() != null
                                                && profile.getBirthDate() != null
                                )
                                .orElse(false)
                )
                .toList();

        if (candidates.isEmpty()) {
            throw new BaseException(
                    MatchingErrorCode.NO_CANDIDATE,
                    "현재 사주 매칭 가능한 사용자가 없습니다."
            );
        }

        // 내 간지 계산
        String myGapja = sajuCalendarService.calculateGapja(myProfile);

        // 후보별 궁합 점수 계산
        Map<Long, Integer> scores = candidates.stream()
                .collect(Collectors.toMap(
                        User::getId,
                        candidate -> {
                            SajuProfile candidateProfile =
                                    sajuProfileRepository
                                            .findByUserId(candidate.getId())
                                            .orElseThrow();

                            String candidateGapja =
                                    sajuCalendarService
                                            .calculateGapja(candidateProfile);

                            return compatibilityCalculator.calculate(
                                    myGapja,
                                    candidateGapja
                            );
                        }
                ));

        // 궁합 점수가 가장 높은 후보 선정
        User selected = candidates.stream()
                .max(
                        Comparator
                                .comparingInt(
                                        (User user) ->
                                                scores.get(user.getId())
                                )
                                .thenComparing(
                                        User::getId,
                                        Comparator.reverseOrder()
                                )
                )
                .orElseThrow();

        int compatibilityScore = scores.get(selected.getId());

        MatchRecommendation recommendation =
                recommendationRepository.save(
                        new MatchRecommendation(
                                requester,
                                selected,
                                MatchingType.SAJU,
                                null,
                                compatibilityScore,
                                "사주 궁합을 바탕으로 추천드려요"
                        )
                );

        if (hasFreeMatch) {

            dailyFreeMatchingService.recordSuccessfulFreeMatch(
                    userId,
                    recommendation
            );

        } else {

            wallet.useCurrency(PAID_MATCH_COST);

            currencyTransactionRepository.save(
                    new CurrencyTransaction(
                            wallet,
                            CurrencyTransactionType.USE,
                            CurrencyReason.EXTRA_MATCH,
                            PAID_MATCH_COST,
                            wallet.getBalance(),
                            "추가 매칭 이용"
                    )
            );

            matchUsageRepository.save(
                    new MatchUsage(
                            requester,
                            recommendation,
                            MatchUsageType.PAID
                    )
            );
        }

        return recommendation;
    }

    private Long getCounterpartUserId(MatchRequest request, Long userId) {
        if (request.getSender().getId().equals(userId)) {
            return request.getReceiver().getId();
        }
        return request.getSender().getId();
    }
}
