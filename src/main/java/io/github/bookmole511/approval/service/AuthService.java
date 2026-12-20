package io.github.bookmole511.approval.service;

import io.github.bookmole511.approval.auth.JwtService;
import io.github.bookmole511.approval.auth.UnauthorizedException;
import io.github.bookmole511.approval.dto.LoginRequest;
import io.github.bookmole511.approval.dto.TokenResponse;
import io.github.bookmole511.approval.entity.AppUser;
import io.github.bookmole511.approval.entity.RefreshToken;
import io.github.bookmole511.approval.mapper.RefreshTokenMapper;
import io.github.bookmole511.approval.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String LOGIN_FAILED = "아이디 또는 비밀번호가 올바르지 않습니다.";

    private final UserMapper userMapper;
    private final RefreshTokenMapper refreshTokenMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${jwt.refresh-expiration}")
    private long refreshExpirationMs;

    @Transactional
    public TokenResponse login(LoginRequest request) {
        AppUser user = userMapper.findByLoginId(request.getLoginId());
        if (user == null
                || !"ACTIVE".equals(user.getStatus())
                || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new UnauthorizedException(LOGIN_FAILED);
        }
        return issueTokens(user.getId());
    }

    @Transactional
    public TokenResponse refresh(String refreshToken) {
        RefreshToken stored = requireActiveRefreshToken(refreshToken);
        AppUser user = userMapper.findById(stored.getUserId());
        if (user == null || !"ACTIVE".equals(user.getStatus())) {
            throw new UnauthorizedException();
        }
        refreshTokenMapper.revoke(stored.getId(), LocalDateTime.now());
        return issueTokens(user.getId());
    }

    @Transactional
    public void logout(String userId, String refreshToken) {
        RefreshToken stored = refreshTokenMapper.findByTokenHash(hash(refreshToken));
        if (stored == null || !userId.equals(stored.getUserId())) {
            throw new UnauthorizedException();
        }
        if (stored.getRevokedAt() == null) {
            refreshTokenMapper.revoke(stored.getId(), LocalDateTime.now());
        }
    }

    private TokenResponse issueTokens(String userId) {
        String refreshToken = newRefreshToken();
        LocalDateTime now = LocalDateTime.now();
        refreshTokenMapper.insert(RefreshToken.builder()
                .id(UUID.randomUUID().toString())
                .userId(userId)
                .tokenHash(hash(refreshToken))
                .expiresAt(now.plusNanos(refreshExpirationMs * 1_000_000))
                .createdAt(now)
                .build());
        return TokenResponse.builder()
                .tokenType("Bearer")
                .accessToken(jwtService.issue(userId))
                .expiresIn(jwtService.getExpirationMs() / 1000)
                .refreshToken(refreshToken)
                .userId(userId)
                .build();
    }

    private RefreshToken requireActiveRefreshToken(String refreshToken) {
        RefreshToken stored = refreshTokenMapper.findByTokenHash(hash(refreshToken));
        if (stored == null
                || stored.getRevokedAt() != null
                || stored.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new UnauthorizedException();
        }
        return stored;
    }

    private String newRefreshToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
