package com.rhythmmaster.service;

import com.rhythmmaster.entity.User;
import com.rhythmmaster.entity.UserInfo;
import com.rhythmmaster.entity.dto.LoginRequest;
import com.rhythmmaster.entity.dto.ChangePasswordRequest;
import com.rhythmmaster.entity.dto.PasswordResetRequest;
import com.rhythmmaster.entity.dto.RegisterRequest;
import com.rhythmmaster.entity.dto.TokenResponse;

public interface AuthService {
    TokenResponse login(LoginRequest request);
    User register(RegisterRequest request);
    void resetPassword(PasswordResetRequest request);
    void changePassword(Long userId, ChangePasswordRequest request);
    User updateProfile(Long userId, User profileData);
    UserInfo updateProfileInfo(Long userId, UserInfo profileInfo);
    User getCurrentUser(Long userId);
}
