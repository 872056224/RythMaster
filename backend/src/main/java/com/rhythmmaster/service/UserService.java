package com.rhythmmaster.service;

import com.rhythmmaster.entity.User;
import com.rhythmmaster.entity.UserInfo;

import java.util.Map;

public interface UserService {
    Map<String, Object> listUsers(int page, int pageSize, String keyword);
    Map<String, Object> listUserInfo(int page, int pageSize, String keyword);
    User createUser(User user);
    User updateUser(Long id, User user);
    void deleteUser(Long id);
    UserInfo getUserInfo(Long userId);
    UserInfo createUserInfo(UserInfo userInfo);
    UserInfo updateUserInfo(Long userId, UserInfo userInfo);
    void deleteUserInfo(Long userId);
    void resetPassword(Long id);
}
