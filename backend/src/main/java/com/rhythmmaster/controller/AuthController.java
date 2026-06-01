package com.rhythmmaster.controller;

import com.rhythmmaster.entity.User;
import com.rhythmmaster.entity.UserInfo;
import com.rhythmmaster.entity.dto.*;
import com.rhythmmaster.security.JwtTokenProvider;
import com.rhythmmaster.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final JwtTokenProvider jwtTokenProvider;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<TokenResponse>> login(@Valid @RequestBody LoginRequest request) {
        TokenResponse tokenResponse = authService.login(request);
        return ResponseEntity.ok(ApiResponse.success("登录成功", tokenResponse));
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<User>> register(@Valid @RequestBody RegisterRequest request) {
        User user = authService.register(request);
        // Clear password before returning
        user.setPassword(null);
        return ResponseEntity.ok(ApiResponse.success("注册成功", user));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(@Valid @RequestBody PasswordResetRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(ApiResponse.success("密码重置成功", null));
    }

    @PostMapping("/change-password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @Valid @RequestBody ChangePasswordRequest request) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.ok(ApiResponse.error(401, "未登录或Token已过期"));
        }
        Long userId;
        try {
            String token = authHeader.replace("Bearer ", "");
            userId = jwtTokenProvider.getUserIdFromToken(token);
        } catch (Exception e) {
            return ResponseEntity.ok(ApiResponse.error(401, "Token无效或已过期"));
        }
        authService.changePassword(userId, request);
        return ResponseEntity.ok(ApiResponse.success("密码修改成功", null));
    }

    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<User>> updateProfile(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestBody User profileData) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.ok(ApiResponse.error(401, "未登录或Token已过期"));
        }
        Long userId;
        try {
            String token = authHeader.replace("Bearer ", "");
            userId = jwtTokenProvider.getUserIdFromToken(token);
        } catch (Exception e) {
            return ResponseEntity.ok(ApiResponse.error(401, "Token无效或已过期"));
        }
        User updated = authService.updateProfile(userId, profileData);
        return ResponseEntity.ok(ApiResponse.success("资料更新成功", updated));
    }

    @PutMapping("/profile-info")
    public ResponseEntity<ApiResponse<UserInfo>> updateProfileInfo(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestBody UserInfo profileInfo) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.ok(ApiResponse.error(401, "未登录或Token已过期"));
        }
        Long userId;
        try {
            String token = authHeader.replace("Bearer ", "");
            userId = jwtTokenProvider.getUserIdFromToken(token);
        } catch (Exception e) {
            return ResponseEntity.ok(ApiResponse.error(401, "Token无效或已过期"));
        }
        UserInfo updated = authService.updateProfileInfo(userId, profileInfo);
        return ResponseEntity.ok(ApiResponse.success("资料更新成功", updated));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<User>> getCurrentUser(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.ok(ApiResponse.error(401, "未登录或Token已过期"));
        }
        Long userId;
        try {
            String token = authHeader.replace("Bearer ", "");
            userId = jwtTokenProvider.getUserIdFromToken(token);
        } catch (Exception e) {
            return ResponseEntity.ok(ApiResponse.error(401, "Token无效或已过期"));
        }
        User user = authService.getCurrentUser(userId);
        return ResponseEntity.ok(ApiResponse.success(user));
    }
}
