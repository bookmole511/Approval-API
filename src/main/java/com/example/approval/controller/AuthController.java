package com.example.approval.controller;

import com.example.approval.auth.JwtAuthFilter;
import com.example.approval.dto.ApiResponse;
import com.example.approval.dto.LoginRequest;
import com.example.approval.dto.RefreshRequest;
import com.example.approval.dto.TokenResponse;
import com.example.approval.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<TokenResponse>> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(ApiResponse.success(authService.login(request), "로그인되었습니다."));
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<TokenResponse>> refresh(@Valid @RequestBody RefreshRequest request) {
        return ResponseEntity.ok(ApiResponse.success(authService.refresh(request.getRefreshToken()), "토큰이 재발급되었습니다."));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @Valid @RequestBody RefreshRequest request,
            HttpServletRequest httpRequest) {
        String userId = (String) httpRequest.getAttribute(JwtAuthFilter.USER_ID_ATTRIBUTE);
        authService.logout(userId, request.getRefreshToken());
        return ResponseEntity.ok(ApiResponse.success(null, "로그아웃되었습니다."));
    }
}
