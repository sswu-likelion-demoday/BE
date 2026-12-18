package com.sujeongring.domain.matching.service;

import com.sujeongring.domain.currency.entity.CurrencyTransaction;
import com.sujeongring.domain.currency.entity.Wallet;
import com.sujeongring.domain.currency.enums.CurrencyReason;
import com.sujeongring.domain.currency.enums.CurrencyTransactionType;
import com.sujeongring.domain.currency.exception.CurrencyErrorCode;
import com.sujeongring.domain.currency.exception.CurrencyException;
import com.sujeongring.domain.currency.repository.CurrencyTransactionRepository;
import com.sujeongring.domain.currency.repository.WalletRepository;
import com.sujeongring.domain.matching.entity.MatchRecommendation;
import com.sujeongring.domain.matching.entity.MatchUsage;
import com.sujeongring.domain.matching.enums.MatchUsageType;
import com.sujeongring.domain.matching.enums.MatchingType;
import com.sujeongring.domain.matching.repository.MatchRecommendationRepository;
import com.sujeongring.domain.matching.repository.MatchUsageRepository;
import com.sujeongring.domain.matching.service.NormalMatching.DailyFreeMatchingService;
import com.sujeongring.domain.relationship.service.RelationshipSlotService;
import com.sujeongring.domain.user.entity.SajuProfile;
import com.sujeongring.domain.user.entity.User;
import com.sujeongring.domain.user.exception.UserErrorCode;
import com.sujeongring.domain.user.repository.SajuProfileRepository;
import com.sujeongring.domain.user.repository.UserRepository;
import com.sujeongring.global.error.exception.BaseException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class MatchingTransactionService {

    private static final int PAID_MATCH_COST = 30;
    private final UserRepository userRepository;
    private final SajuProfileRepository sajuProfileRepository;
    private final MatchRecommendationRepository recommendationRepository;
    private final MatchUsageRepository matchUsageRepository;
    private final DailyFreeMatchingService dailyFreeMatchingService;
    private final RelationshipSlotService relationshipSlotService;
    private final WalletRepository walletRepository;
    private final CurrencyTransactionRepository currencyTransactionRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Optional<MatchRecommendation> save(Long userId, MatchingCandidateReader.Selection selection) {
        // OSIV가 활성화된 경우 읽기 단계에서 관리된 엔티티가 남을 수 있다.
        // 쓰기 단계에서 이전 스냅샷을 재사용하지 않는다.
        entityManager.clear();
        Long candidateId = selection.candidateId();
        if (userId.equals(candidateId)) {
            return Optional.empty();
        }

        // MatchRequestService.acceptMatchRequest와 같은 순서로 두 행 잠금.
        Long firstId = Math.min(userId, candidateId);
        Long secondId = Math.max(userId, candidateId);
        Optional<User> firstUser = userRepository.findByIdForUpdate(firstId);
        Optional<User> secondUser = userRepository.findByIdForUpdate(secondId);
        User requester = (userId.equals(firstId) ? firstUser : secondUser)
                .orElseThrow(() -> selection.type() == MatchingType.SAJU
                        ? new BaseException(UserErrorCode.USER_NOT_FOUND)
                        : new IllegalArgumentException("사용자를 찾을 수 없습니다."));
        User candidate = (candidateId.equals(firstId) ? firstUser : secondUser).orElse(null);
        MatchingCandidateReader.validateUser(requester, selection.type());
        relationshipSlotService.validateAvailableSlot(userId);

        // 후보가 변경되었으면 차감 없이 종료하고 호출자가 다시 선정한다.
        if (candidate == null || userRepository.countMatchingCandidate(
                userId, candidateId, LocalDateTime.now()) == 0) {
            return Optional.empty();
        }

        SajuProfile requesterProfile = null;
        SajuProfile candidateProfile = null;
        if (selection.type() == MatchingType.SAJU) {
            requesterProfile = sajuProfileRepository.findByUserId(userId).orElse(null);
            candidateProfile = sajuProfileRepository.findByUserId(candidateId).orElse(null);
            if (requesterProfile == null || candidateProfile == null
                    || !selection.requesterSaju().matches(requesterProfile)
                    || !selection.candidateSaju().matches(candidateProfile)) {
                return Optional.empty();
            }
        }

        // 무료 횟수와 잔액은 반드시 행 락 획득 이후 최신 상태로 확인한다.
        boolean hasFreeMatch = dailyFreeMatchingService.getStatus(userId)
                .weeklyMatching().remaining() > 0;
        Wallet wallet = null;
        if (!hasFreeMatch) {
            wallet = walletRepository.findByUserIdForUpdate(userId)
                    .orElseThrow(() -> new CurrencyException(CurrencyErrorCode.WALLET_NOT_FOUND));
            // getStatus가 먼저 지갑을 읽었더라도 락 획득 후 잔액을 갱신한다.
            entityManager.refresh(wallet, LockModeType.PESSIMISTIC_WRITE);
            if (wallet.getBalance() < PAID_MATCH_COST) {
                throw new CurrencyException(CurrencyErrorCode.INSUFFICIENT_CURRENCY_BALANCE);
            }
        }

        // 레거시 캐시 미스는 이미 계산한 값을 사용한다. 최종 선정된 두 사람만 갱신.
        if (requesterProfile != null && !requesterProfile.hasCachedGapja()) {
            requesterProfile.updateSajuData(selection.requesterSaju().gapja());
        }
        if (candidateProfile != null && !candidateProfile.hasCachedGapja()) {
            candidateProfile.updateSajuData(selection.candidateSaju().gapja());
        }

        MatchRecommendation recommendation = recommendationRepository.save(
                new MatchRecommendation(requester, candidate, selection.type(),
                        selection.matchingScore(), selection.compatibilityScore(),
                        selection.introduction()));

        if (hasFreeMatch) {
            dailyFreeMatchingService.recordSuccessfulFreeMatch(userId, recommendation);
        } else {
            wallet.useCurrency(PAID_MATCH_COST);
            currencyTransactionRepository.save(new CurrencyTransaction(wallet,
                    CurrencyTransactionType.USE, CurrencyReason.EXTRA_MATCH,
                    PAID_MATCH_COST, wallet.getBalance(), "추가 매칭 이용"));
            matchUsageRepository.save(new MatchUsage(requester, recommendation, MatchUsageType.PAID));
        }
        return Optional.of(recommendation);
    }
}
