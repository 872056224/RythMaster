package com.rhythmmaster.service.impl;

import com.rhythmmaster.dao.UserDao;
import com.rhythmmaster.entity.User;
import com.rhythmmaster.entity.UserInfo;
import com.rhythmmaster.entity.dto.LoginRequest;
import com.rhythmmaster.entity.dto.ChangePasswordRequest;
import com.rhythmmaster.entity.dto.PasswordResetRequest;
import com.rhythmmaster.entity.dto.RegisterRequest;
import com.rhythmmaster.entity.dto.TokenResponse;
import com.rhythmmaster.exception.BusinessException;
import com.rhythmmaster.security.JwtTokenProvider;
import com.rhythmmaster.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserDao userDao;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    @Override
    public TokenResponse login(LoginRequest request) {
        User user = userDao.findByUsername(request.getUsername());
        if (user == null) {
            throw new BusinessException(401, "用户名或密码错误");
        }
        if (user.getStatus() == 0) {
            throw new BusinessException(403, "账号已被禁用，请联系管理员");
        }
        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BusinessException(401, "用户名或密码错误");
        }

        String token = jwtTokenProvider.generateToken(user.getId(), user.getUsername(), user.getRole());
        long expiration = jwtTokenProvider.getExpiration();

        return TokenResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .expiresIn(expiration)
                .username(user.getUsername())
                .role(user.getRole())
                .build();
    }

    @Override
    @Transactional
    public User register(RegisterRequest request) {
        // Check username uniqueness
        if (userDao.findByUsername(request.getUsername()) != null) {
            throw new BusinessException(400, "用户名已存在");
        }
        // Check email uniqueness
        if (userDao.findByEmail(request.getEmail()) != null) {
            throw new BusinessException(400, "邮箱已被注册");
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setEmail(request.getEmail());
        user.setRole("user");
        user.setStatus(1);

        // Parse birthday if provided
        if (request.getBirthday() != null && !request.getBirthday().isEmpty()) {
            try {
                user.setBirthday(LocalDate.parse(request.getBirthday()));
            } catch (Exception e) {
                throw new BusinessException(400, "生日格式不正确，请使用 YYYY-MM-DD 格式");
            }
        }

        userDao.insertUser(user);
        log.info("User registered: {}", user.getUsername());

        // Also create a tb_user_info record for sync
        com.rhythmmaster.entity.UserInfo userInfo = new com.rhythmmaster.entity.UserInfo();
        userInfo.setUserId(user.getId());
        userInfo.setName(request.getUsername()); // default name = username
        userInfo.setStatus("active");
        userDao.insertUserInfo(userInfo);
        log.info("UserInfo created for userId={}", user.getId());

        return user;
    }

    @Override
    @Transactional
    public void resetPassword(PasswordResetRequest request) {
        // Verify new password matches confirm password
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BusinessException(400, "新密码与确认密码不一致");
        }

        // Find user by email
        User user = userDao.findByEmail(request.getEmail());
        if (user == null) {
            throw new BusinessException(404, "该邮箱未注册");
        }

        // Update password
        userDao.updatePassword(user.getId(), passwordEncoder.encode(request.getNewPassword()));
        log.info("Password reset for user: {}", user.getUsername());
    }

    @Override
    @Transactional
    public User updateProfile(Long userId, User profileData) {
        try {
            User user = userDao.findById(userId);
            if (user == null) {
                throw new BusinessException(404, "用户不存在");
            }
            // Only allow updating safe fields with uniqueness checks
            if (profileData.getUsername() != null && !profileData.getUsername().equals(user.getUsername())) {
                User existing = userDao.findByUsername(profileData.getUsername());
                if (existing != null && !existing.getId().equals(userId)) {
                    throw new BusinessException(400, "用户名已被占用");
                }
                user.setUsername(profileData.getUsername());
            }
            if (profileData.getEmail() != null && !profileData.getEmail().equals(user.getEmail())) {
                User existing = userDao.findByEmail(profileData.getEmail());
                if (existing != null && !existing.getId().equals(userId)) {
                    throw new BusinessException(400, "邮箱已被占用");
                }
                user.setEmail(profileData.getEmail());
            }
            if (profileData.getBirthday() != null) {
                user.setBirthday(profileData.getBirthday());
            }
            userDao.updateUser(user);
            log.info("Profile updated for user: {}", user.getUsername());
            user.setPassword(null);
            return user;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("Profile update failed for userId={}: {}", userId, e.getMessage(), e);
            throw new BusinessException(500, "资料更新失败：" + e.getMessage());
        }
    }

    @Override
    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        // Verify new password matches confirm password
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BusinessException(400, "新密码与确认密码不一致");
        }

        // Find user by userId
        User user = userDao.findById(userId);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }

        // Verify old password
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new BusinessException(400, "旧密码不正确");
        }

        // Update password
        userDao.updatePassword(userId, passwordEncoder.encode(request.getNewPassword()));
        log.info("Password changed for user: {}", user.getUsername());
    }

    @Override
    @Transactional
    public UserInfo updateProfileInfo(Long userId, UserInfo profileInfo) {
        UserInfo existing = userDao.findUserInfoByUserId(userId);
        if (existing == null) {
            throw new BusinessException(404, "用户信息不存在");
        }
        profileInfo.setUserId(userId);
        userDao.updateUserInfo(profileInfo);
        log.info("Profile info updated for userId={}", userId);
        return userDao.findUserInfoByUserId(userId);
    }

    @Override
    public User getCurrentUser(Long userId) {
        User user = userDao.findById(userId);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }
        user.setPassword(null);
        return user;
    }
}
