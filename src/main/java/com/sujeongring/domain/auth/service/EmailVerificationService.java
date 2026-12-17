package com.sujeongring.domain.auth.service;

import com.sujeongring.domain.auth.dto.response.EmailSendResponse;
import com.sujeongring.domain.auth.exception.AuthErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import com.sujeongring.domain.auth.dto.response.EmailVerifyResponse;
import com.sujeongring.global.error.ErrorCode;
import com.sujeongring.domain.auth.validator.SchoolEmailValidator;
import com.sujeongring.global.error.exception.BaseException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.*;

import com.sujeongring.domain.auth.enums.EmailVerificationPurpose;
import org.springframework.data.redis.core.script.DefaultRedisScript;


@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    private static final int EXPIRES_IN = 300;
    static final String KEY_PREFIX =
            "email:v2:code:";

    private static final String VERIFIED_KEY_PREFIX =
            "email:v2:proof:";

    //토큰 유효 시간 15븐
    private static final int TOKEN_EXPIRES_IN = 900;

    private final SchoolEmailValidator schoolEmailValidator;
    final SecureRandom secureRandom = new SecureRandom();

    private final StringRedisTemplate redisTemplate;
    private final JavaMailSender mailSender;
    private String from;
    private final AuthRateLimitService authRateLimitService;

    public EmailSendResponse sendVerificationCode(
            String email,
            EmailVerificationPurpose purpose,
            String ip
    ) {
        email = schoolEmailValidator.validate(email);

        authRateLimitService.checkEmailSendLimit(email, ip);


        String code = generateVerificationCode();

        String key = KEY_PREFIX + purpose.name() + ":" + email;
    //인증번호, 초기 실패 횟수 저장
        redisTemplate.opsForValue().set(
                key,
                code + ":0",
                Duration.ofSeconds(EXPIRES_IN)
        );

        sendEmail(email, code);

        return new EmailSendResponse(EXPIRES_IN);
    }

    //이메일 인증번호가 6자리 발급
    private String generateVerificationCode() {
        int code = secureRandom.nextInt(900000) + 100000;
        return String.valueOf(code);
    }

    //인증 성공 일회용 토큰 발급
    private String generateVerificationToken() {

        byte[] randomBytes = new byte[32];

        secureRandom.nextBytes(randomBytes);

        return HexFormat.of().formatHex(randomBytes);
    }

    private String hashToken(String token) {

        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    token.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private void sendEmail(
            String email,
            String verificationCode
    ) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(email);
        message.setSubject("[수정구함] 이메일 인증번호");
        message.setText(
                "수정구함 이메일 인증번호입니다.\n\n"
                        + "인증번호: " + verificationCode
                        + "\n\n인증번호는 5분 동안 유효합니다."
        );

        mailSender.send(message);
    }

    private static final DefaultRedisScript<Long>
            VERIFY_CODE_SCRIPT = new DefaultRedisScript<>(
            """
            local state = redis.call('GET', KEYS[1])
    
            if not state then
                return 0
            end
    
            local savedCode, failures =
                string.match(state, '^(%d+):(%d+)$')
    
            if not savedCode then
                return 0
            end
    
            if savedCode ~= ARGV[1] then
    
                failures = tonumber(failures) + 1
    
                if failures >= 5 then
                    redis.call('DEL', KEYS[1])
                    return -2
                end
    
                redis.call(
                    'SET',
                    KEYS[1],
                    savedCode .. ':' .. failures,
                    'KEEPTTL'
                )
    
                return -1
            end
    
            redis.call('DEL', KEYS[1])
    
            return 1
            """,
            Long.class
    );

    public EmailVerifyResponse verifyCode(
            String email,
            String inputCode,
            EmailVerificationPurpose purpose,
            String ip
    ) {
        email = schoolEmailValidator.validate(email);

        authRateLimitService.checkEmailVerifyLimit(email, ip);

        String verificationKey =
                KEY_PREFIX + purpose.name() + ":" + email;

        Long result = redisTemplate.execute(
                VERIFY_CODE_SCRIPT,
                List.of(verificationKey),
                inputCode
        );

        if (Long.valueOf(0L).equals(result)) {
            throw new BaseException(
                    AuthErrorCode.VERIFICATION_CODE_EXPIRED
            );
        }

        if (!Long.valueOf(1L).equals(result)) {
            throw new BaseException(
                    AuthErrorCode.INVALID_VERIFICATION_CODE
            );
        }

        if (Long.valueOf(-2L).equals(result)) {
            throw new BaseException(
                    AuthErrorCode.EMAIL_VERIFICATION_ATTEMPTS_EXCEEDED
            );
        }

        // 새로운 일회용 인증 토큰 생성
        String token = generateVerificationToken();

        String verifiedKey = VERIFIED_KEY_PREFIX
                + purpose.name() + ":" + email
                + ":" + hashToken(token);

        redisTemplate.opsForValue().set(
                verifiedKey,
                "true",
                Duration.ofSeconds(TOKEN_EXPIRES_IN)
        );

        return new EmailVerifyResponse(
                true,
                token,
                TOKEN_EXPIRES_IN
        );
    }

    public void consumeVerificationToken(
            String email,
            EmailVerificationPurpose purpose,
            String token
    ) {
        email = schoolEmailValidator.validate(email);

        if (token == null || !token.matches("^[a-f0-9]{64}$")) {
            throw new BaseException(
                    AuthErrorCode.EMAIL_NOT_VERIFIED
            );
        }

        String key = VERIFIED_KEY_PREFIX
                + purpose.name() + ":" + email
                + ":" + hashToken(token);

        String verified =
                redisTemplate.opsForValue().getAndDelete(key);

        if (!"true".equals(verified)) {
            throw new BaseException(
                    AuthErrorCode.EMAIL_NOT_VERIFIED
            );
        }
    }
}