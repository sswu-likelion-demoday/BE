package com.sujeongring.domain.auth.validator;

import com.sujeongring.domain.auth.exception.AuthErrorCode;
import com.sujeongring.global.error.exception.BaseException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.regex.Pattern;

@Component
public class SchoolEmailValidator {

    private final Pattern emailPattern;

    public SchoolEmailValidator(
            @Value("${auth.email.allowed-domain}")
            String allowedDomain
    ) {
        this.emailPattern = Pattern.compile(
                "^[0-9]{8}@" +
                        Pattern.quote(allowedDomain.toLowerCase(Locale.ROOT)) +
                        "$"
        );
    }

    // 학교 이메일 형식 및 도메인 검증
    public String validate(String email) {

        if (email == null) {
            throw new BaseException(
                    AuthErrorCode.INVALID_EMAIL_DOMAIN
            );
        }

        String normalizedEmail =
                email.trim().toLowerCase(Locale.ROOT);

        if (!emailPattern.matcher(normalizedEmail).matches()) {
            throw new BaseException(
                    AuthErrorCode.INVALID_EMAIL_DOMAIN
            );
        }

        return normalizedEmail;
    }

    // 학교 이메일과 학번이 일치하는지 검증
    public String validateStudentEmail(
            String email,
            String studentNumber
    ) {
        String normalizedEmail = validate(email);

        String emailStudentNumber =
                normalizedEmail.substring(
                        0,
                        normalizedEmail.indexOf("@")
                );

        if (!emailStudentNumber.equals(studentNumber)) {
            throw new BaseException(
                    AuthErrorCode.STUDENT_NUMBER_MISMATCH
            );
        }

        return normalizedEmail;
    }
}