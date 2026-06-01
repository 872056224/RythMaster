package com.rhythmmaster.dao;

import com.rhythmmaster.entity.User;
import com.rhythmmaster.entity.UserInfo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface UserDao {

    // User operations
    User findByUsername(@Param("username") String username);

    User findByEmail(@Param("email") String email);

    User findById(@Param("id") Long id);

    int insertUser(User user);

    int updateUser(User user);

    int updatePassword(@Param("id") Long id, @Param("password") String password);

    int deleteUser(@Param("id") Long id);

    List<User> findAllUsers(@Param("offset") int offset, @Param("limit") int limit);

    int countUsers();

    List<User> searchUsers(@Param("keyword") String keyword, @Param("offset") int offset, @Param("limit") int limit);

    int countSearchUsers(@Param("keyword") String keyword);

    // UserInfo operations
    UserInfo findUserInfoByUserId(@Param("userId") Long userId);

    List<UserInfo> findAllUserInfo(@Param("offset") int offset, @Param("limit") int limit);

    int countUserInfo();

    List<UserInfo> searchUserInfo(@Param("keyword") String keyword, @Param("offset") int offset, @Param("limit") int limit);

    int countSearchUserInfo(@Param("keyword") String keyword);

    int insertUserInfo(UserInfo userInfo);

    int updateUserInfo(UserInfo userInfo);

    int deleteUserInfoByUserId(@Param("userId") Long userId);
}
