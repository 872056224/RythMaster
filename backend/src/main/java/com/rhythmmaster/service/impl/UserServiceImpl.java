package com.rhythmmaster.service.impl;

import com.rhythmmaster.dao.UserDao;
import com.rhythmmaster.entity.User;
import com.rhythmmaster.entity.UserInfo;
import com.rhythmmaster.exception.BusinessException;
import com.rhythmmaster.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserDao userDao;
    private final PasswordEncoder passwordEncoder;

    @Override
    public Map<String, Object> listUsers(int page, int pageSize, String keyword) {
        int offset = (page - 1) * pageSize;
        List<User> users;
        int total;

        if (keyword != null && !keyword.trim().isEmpty()) {
            users = userDao.searchUsers(keyword.trim(), offset, pageSize);
            total = userDao.countSearchUsers(keyword.trim());
        } else {
            users = userDao.findAllUsers(offset, pageSize);
            total = userDao.countUsers();
        }

        // Clear passwords and merge user info
        List<Map<String, Object>> mergedList = new java.util.ArrayList<>();
        for (User u : users) {
            Map<String, Object> merged = new HashMap<>();
            merged.put("id", u.getId());
            merged.put("username", u.getUsername());
            merged.put("email", u.getEmail());
            merged.put("role", u.getRole());
            merged.put("status", u.getStatus());
            merged.put("createdAt", u.getCreatedAt());

            // Fetch user_info
            UserInfo info = userDao.findUserInfoByUserId(u.getId());
            if (info != null) {
                merged.put("name", info.getName());
                merged.put("age", info.getAge());
                merged.put("gender", info.getGender());
                merged.put("phone", info.getPhone());
                merged.put("address", info.getAddress());
            }
            mergedList.add(merged);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("total", total);
        result.put("page", page);
        result.put("pageSize", pageSize);
        result.put("records", mergedList);
        return result;
    }

    @Override
    public Map<String, Object> listUserInfo(int page, int pageSize, String keyword) {
        int offset = (page - 1) * pageSize;
        List<UserInfo> list;
        int total;

        if (keyword != null && !keyword.trim().isEmpty()) {
            list = userDao.searchUserInfo(keyword.trim(), offset, pageSize);
            total = userDao.countSearchUserInfo(keyword.trim());
        } else {
            list = userDao.findAllUserInfo(offset, pageSize);
            total = userDao.countUserInfo();
        }

        Map<String, Object> result = new HashMap<>();
        result.put("total", total);
        result.put("page", page);
        result.put("pageSize", pageSize);
        result.put("records", list);
        return result;
    }

    @Override
    @Transactional
    public User createUser(User user) {
        // Check username uniqueness
        if (userDao.findByUsername(user.getUsername()) != null) {
            throw new BusinessException(400, "用户名已存在");
        }
        // Check email uniqueness
        if (user.getEmail() != null && userDao.findByEmail(user.getEmail()) != null) {
            throw new BusinessException(400, "邮箱已被注册");
        }
        // Encode password if provided
        if (user.getPassword() != null && !user.getPassword().isEmpty()) {
            user.setPassword(passwordEncoder.encode(user.getPassword()));
        }
        if (user.getRole() == null) {
            user.setRole("user");
        }
        if (user.getStatus() == null) {
            user.setStatus(1);
        }

        userDao.insertUser(user);
        log.info("User created: {}", user.getUsername());
        user.setPassword(null);
        return user;
    }

    @Override
    @Transactional
    public User updateUser(Long id, User user) {
        User existing = userDao.findById(id);
        if (existing == null) {
            throw new BusinessException(404, "用户不存在");
        }
        // If trying to change username, check uniqueness
        if (user.getUsername() != null && !user.getUsername().equals(existing.getUsername())) {
            if (userDao.findByUsername(user.getUsername()) != null) {
                throw new BusinessException(400, "用户名已存在");
            }
        }
        // If trying to change email, check uniqueness
        if (user.getEmail() != null && !user.getEmail().equals(existing.getEmail())) {
            if (userDao.findByEmail(user.getEmail()) != null) {
                throw new BusinessException(400, "邮箱已被注册");
            }
        }
        // Encode password if provided
        if (user.getPassword() != null && !user.getPassword().isEmpty()) {
            user.setPassword(passwordEncoder.encode(user.getPassword()));
        } else {
            user.setPassword(null); // Don't update password if not provided
        }

        user.setId(id);
        userDao.updateUser(user);
        log.info("User updated: id={}", id);
        return userDao.findById(id);
    }

    @Override
    @Transactional
    public void deleteUser(Long id) {
        User existing = userDao.findById(id);
        if (existing == null) {
            throw new BusinessException(404, "用户不存在");
        }
        // Prevent deleting the last admin
        if ("admin".equals(existing.getRole())) {
            List<User> admins = userDao.searchUsers("admin", 0, 100);
            long adminCount = admins.stream().filter(u -> "admin".equals(u.getRole())).count();
            if (adminCount <= 1) {
                throw new BusinessException(400, "不能删除最后一个管理员账号");
            }
        }
        // Delete user info first (CASCADE should handle this, but be explicit)
        userDao.deleteUserInfoByUserId(id);
        userDao.deleteUser(id);
        log.info("User deleted: id={}", id);
    }

    @Override
    public UserInfo getUserInfo(Long userId) {
        return userDao.findUserInfoByUserId(userId);
    }

    @Override
    @Transactional
    public UserInfo createUserInfo(UserInfo userInfo) {
        // Verify user exists
        if (userDao.findById(userInfo.getUserId()) == null) {
            throw new BusinessException(404, "关联用户不存在");
        }
        // Check if user already has info
        if (userDao.findUserInfoByUserId(userInfo.getUserId()) != null) {
            throw new BusinessException(400, "该用户已有详细信息");
        }
        if (userInfo.getStatus() == null) {
            userInfo.setStatus("active");
        }
        userDao.insertUserInfo(userInfo);
        log.info("UserInfo created for userId={}", userInfo.getUserId());
        return userInfo;
    }

    @Override
    @Transactional
    public UserInfo updateUserInfo(Long userId, UserInfo userInfo) {
        UserInfo existing = userDao.findUserInfoByUserId(userId);
        if (existing == null) {
            throw new BusinessException(404, "用户信息不存在");
        }
        userInfo.setUserId(userId);
        userDao.updateUserInfo(userInfo);
        log.info("UserInfo updated for userId={}", userId);
        return userDao.findUserInfoByUserId(userId);
    }

    @Override
    @Transactional
    public void deleteUserInfo(Long userId) {
        if (userDao.findUserInfoByUserId(userId) == null) {
            throw new BusinessException(404, "用户信息不存在");
        }
        userDao.deleteUserInfoByUserId(userId);
        log.info("UserInfo deleted for userId={}", userId);
    }

    @Override
    @Transactional
    public void resetPassword(Long id) {
        User user = userDao.findById(id);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }
        user.setPassword(passwordEncoder.encode("12345678"));
        userDao.updateUser(user);
        log.info("Password reset for user id={}", id);
    }
}
