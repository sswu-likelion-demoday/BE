package com.sujeongring.domain.user.service;

import com.sujeongring.domain.matching.service.SajuMatching.SajuCalendarService;
import com.sujeongring.domain.user.dto.request.SajuSettingsRequest;
import com.sujeongring.domain.user.dto.response.SajuSettingsResponse;
import com.sujeongring.domain.user.entity.SajuProfile;
import com.sujeongring.domain.user.entity.User;
import com.sujeongring.domain.user.repository.SajuProfileRepository;
import com.sujeongring.domain.user.repository.UserRepository;
import com.sujeongring.domain.user.exception.UserErrorCode;
import com.sujeongring.global.error.exception.BaseException;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SajuProfileService {

    private final SajuProfileRepository sajuProfileRepository;
    private final UserRepository userRepository;
    private final SajuCalendarService sajuCalendarService;

    // 사주 설정 조회
    @Transactional(readOnly = true)
    public SajuSettingsResponse getSettings(Long userId) {

        return sajuProfileRepository.findByUserId(userId)
                .map(SajuSettingsResponse::from)
                .orElseGet(SajuSettingsResponse::disabled);
    }

    @Transactional
    public SajuSettingsResponse updateSettings(
            Long userId,
            SajuSettingsRequest request
    ) {

        // 사용자 조회 및 행 잠금
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() ->
                        new BaseException(UserErrorCode.USER_NOT_FOUND)
                );

        // 기존 사주 프로필 조회
        SajuProfile profile = sajuProfileRepository
                .findByUserId(userId)
                .orElse(null);

        boolean isNew = profile == null;
        if (isNew) {

            // 최초 등록
            profile = new SajuProfile(
                    user,
                    request.matchingEnabled(),
                    request.calendarType(),
                    request.birthDate(),
                    request.birthTime()
            );


        } else {

            // 기존 설정 변경
            profile.updateSettings(
                    request.matchingEnabled(),
                    request.calendarType(),
                    request.birthDate(),
                    request.birthTime()
            );
        }

        // 신규 활성화 또는 출생 정보 변경으로 캐시가 무효화된 경우에만 계산한다.
        if (profile.isMatchingEnabled() && !profile.hasCachedGapja()) {
            profile.updateSajuData(calculateGapjaSafely(profile));
        }
        if (isNew) {
            sajuProfileRepository.save(profile);
        }

        return SajuSettingsResponse.from(profile);
    }

    // 별도 점검/백필 작업에서 호출한다. 사용자 한 명씩 짧은 트랜잭션으로 처리.
    @Transactional
    public boolean backfillGapja(Long userId) {
        if (userRepository.findByIdForUpdate(userId).isEmpty()) {
            return false;
        }
        SajuProfile profile = sajuProfileRepository.findByUserId(userId).orElse(null);
        if (profile == null || !profile.isMatchingEnabled() || profile.hasCachedGapja()
                || profile.getBirthDate() == null || profile.getCalendarType() == null) {
            return false;
        }
        profile.updateSajuData(calculateGapjaSafely(profile));
        return true;
    }

    // 기존 달력 라이브러리 인스턴스가 공유되는 경우를 대비해 계산 호출만 직렬화.
    private String calculateGapjaSafely(SajuProfile profile) {
        synchronized (sajuCalendarService) {
            return sajuCalendarService.calculateGapja(profile);
        }
    }
}
