package com.sujeongring.domain.auth.service;

import com.sujeongring.domain.auth.exception.AuthErrorCode;
import com.sujeongring.global.error.exception.BaseException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthRateLimitService {

    private final StringRedisTemplate redisTemplate;

    private static final DefaultRedisScript<Long>
            RATE_LIMIT_SCRIPT = new DefaultRedisScript<>(
            """
            local count = tonumber(
                redis.call('GET', KEYS[1]) or '0'
            )

            if count >= tonumber(ARGV[1]) then
                return 0
            end

            count = redis.call('INCR', KEYS[1])

            if count == 1 then
                redis.call('EXPIRE', KEYS[1], ARGV[2])
            end

            return 1
            """,
            Long.class
    );

    public void checkLimit(
            String key,
            long maxRequests,
            Duration duration
    ) {

        Long result = redisTemplate.execute(
                RATE_LIMIT_SCRIPT,
                List.of(key),
                String.valueOf(maxRequests),
                String.valueOf(duration.toSeconds())
        );

        if (!Long.valueOf(1L).equals(result)) {
            throw new BaseException(
                    AuthErrorCode.TOO_MANY_REQUESTS
            );
        }
    }

    public void checkEmailSendLimit(String email, String ip) {

        // IP별 시간당 요청 20회
        checkLimit(
                "auth:limit:email:send:ip:" + ip,
                20,
                Duration.ofHours(1)
        );

        // 이메일별 재전송 60초 제한
        checkLimit(
                "auth:limit:email:cooldown:" + email,
                1,
                Duration.ofSeconds(60)
        );

        // 이메일별 시간당 발송 시도 5회
        checkLimit(
                "auth:limit:email:send:" + email,
                5,
                Duration.ofHours(1)
        );
    }

    public void checkEmailVerifyLimit(String email, String ip) {

        checkLimit(
                "auth:limit:email:verify:ip:" + ip,
                100,
                Duration.ofHours(1)
        );

        checkLimit(
                "auth:limit:email:verify:" + email,
                20,
                Duration.ofHours(1)
        );
    }

    public void checkLoginLimit(String studentNumber, String ip) {

        checkLimit(
                "auth:limit:login:ip:" + ip,
                30,
                Duration.ofMinutes(10)
        );

        if (studentNumber == null ||
                !studentNumber.matches("^[0-9]{8}$")) {
            throw new BaseException(
                    AuthErrorCode.INVALID_LOGIN_REQUEST
            );
        }

        checkLimit(
                "auth:limit:login:student:" + studentNumber,
                5,
                Duration.ofMinutes(10)
        );
    }
}