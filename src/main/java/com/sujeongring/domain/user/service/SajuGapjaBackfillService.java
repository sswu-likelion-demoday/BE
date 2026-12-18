package com.sujeongring.domain.user.service;

import com.sujeongring.domain.user.repository.SajuProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SajuGapjaBackfillService {
    private final SajuProfileRepository repository;
    private final SajuProfileService profileService;

    public record BatchResult(long nextCursor, int updated, boolean finished, List<Long> failedIds) {}

    // 운영자가 별도 관리 작업에서 호출. 자동 스케줄이나 공개 API는 추가하지 않는다.
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public BatchResult backfillBatch(long afterUserId, int batchSize) {
        if (batchSize < 1 || batchSize > 500 || afterUserId < 0) {
            throw new IllegalArgumentException("batchSize는 1~500, cursor는 0 이상이어야 합니다.");
        }
        List<Long> ids = repository.findUncachedUserIdsAfter(afterUserId, PageRequest.of(0, batchSize));
        int updated = 0;
        List<Long> failedIds = new ArrayList<>();
        for (Long id : ids) {
            try {
                if (profileService.backfillGapja(id)) updated++;
            } catch (RuntimeException ex) {
                // 실패 ID를 호출자에게 반환하여 별도로 점검/재처리할 수 있게 한다.
                failedIds.add(id);
            }
        }
        long nextCursor = ids.isEmpty() ? afterUserId : ids.get(ids.size() - 1);
        return new BatchResult(nextCursor, updated, ids.size() < batchSize, List.copyOf(failedIds));
    }
}
