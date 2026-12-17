package com.sujeongring.global.jwt;

import com.sujeongring.domain.auth.exception.AuthErrorCode;
import com.sujeongring.global.error.exception.BaseException;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

@Component
public class JwtTokenProvider {

    private static final String ACCESS = "ACCESS";
    private static final String REFRESH = "REFRESH";


    private final SecretKey secretKey;
    private final JwtParser jwtParser;

    private final long accessTokenExpiration;
    private final long refreshTokenExpiration;

    public JwtTokenProvider(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.access-token-expiration}") long accessTokenExpiration,
            @Value("${jwt.refresh-token-expiration}") long refreshTokenExpiration
    ) {
        this.secretKey = Keys.hmacShaKeyFor(
                secret.getBytes(StandardCharsets.UTF_8)
        );
        this.jwtParser = Jwts.parser().verifyWith(secretKey).build();
        this.accessTokenExpiration = accessTokenExpiration;
        this.refreshTokenExpiration = refreshTokenExpiration;
    }

  //토큰 생성
    public String createAccessToken(Long userId) {
        return createToken(
                userId,
                ACCESS,
                accessTokenExpiration
        );
    }

    public String createRefreshToken(Long userId) {
        return createToken(
                userId,
                REFRESH,
                refreshTokenExpiration
        );
    }

    //jwt 생성
    private String createToken(
            Long userId,
            String tokenType,
            long expiration
    ) {
        Date now = new Date();
        Date expiryDate = new Date(
                now.getTime() + expiration
        );

        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(String.valueOf(userId))
                .claim("type", tokenType)
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(secretKey)
                .compact();
    }

    private Claims parseClaims(String token) {
        return jwtParser
                .parseSignedClaims(token)
                .getPayload();
    }

    public long getRefreshTokenExpiration() {
        return refreshTokenExpiration;
    }

    //토큰 유효성 검증
    // Access Token 검증
    public Long validateAccessToken(String token) {
        return validateTokenType(
                token,
                ACCESS,
                AuthErrorCode.INVALID_ACCESS_TOKEN,
                AuthErrorCode.INVALID_ACCESS_TOKEN
        );
    }

    // Refresh Token 유효성 및 만료 여부 검증
    public Long validateRefreshToken(String token) {
        return validateTokenType(
                token,
                REFRESH,
                AuthErrorCode.INVALID_REFRESH_TOKEN,
                AuthErrorCode.EXPIRED_REFRESH_TOKEN
        );
    }

    //공통 토큰 검증
    private Long validateTokenType(
            String token,
            String expectedType,
            AuthErrorCode invalidErrorCode,
            AuthErrorCode expiredErrorCode
    ) {
        try {
            Claims claims = parseClaims(token);

            String tokenType =
                    claims.get("type", String.class);

            if (!expectedType.equals(tokenType)) {
                throw new BaseException(invalidErrorCode);
            }

            if (claims.getExpiration() == null) {
                throw new BaseException(invalidErrorCode);
            }

            Long userId = Long.valueOf(claims.getSubject());

            if (userId <= 0) {
                throw new BaseException(invalidErrorCode);
            }

            return userId;

        } catch (ExpiredJwtException e) {
            throw new BaseException(expiredErrorCode);

        } catch (JwtException | IllegalArgumentException e) {
            throw new BaseException(invalidErrorCode);
        }
    }
}
