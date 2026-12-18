package com.sujeongring.domain.matching.service.SajuMatching;

import com.sujeongring.domain.matching.entity.MatchRecommendation;
import com.sujeongring.domain.matching.service.MatchingCandidateReader;
import com.sujeongring.domain.matching.service.MatchingTransactionService;
import com.sujeongring.domain.matching.exception.MatchingErrorCode;
import com.sujeongring.global.error.exception.BaseException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class SajuMatchingService {

    private static final int MAX_ATTEMPTS = 3;
    private final MatchingCandidateReader candidateReader;
    private final MatchingTransactionService matchingTransactionService;

    // 오케스트레이션 자체는 트랜잭션을 잡지 않는다.
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public MatchRecommendation matchSaju(Long userId) {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            MatchingCandidateReader.Selection selection = candidateReader.selectSaju(userId);
            Optional<MatchRecommendation> result =
                    matchingTransactionService.save(userId, selection);
            if (result.isPresent()) {
                return result.get();
            }
            // 조회 후 후보 조건이 바뀌었으면 새 읽기 트랜잭션에서 다시 선정한다.
        }
        throw new BaseException(MatchingErrorCode.NO_CANDIDATE, "현재 사주 매칭 가능한 사용자가 없습니다.");
    }
}
