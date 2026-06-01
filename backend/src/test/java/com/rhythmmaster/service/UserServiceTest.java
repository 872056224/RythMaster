package com.rhythmmaster.service;

import com.rhythmmaster.dao.UserDao;
import com.rhythmmaster.entity.User;
import com.rhythmmaster.entity.UserInfo;
import com.rhythmmaster.exception.BusinessException;
import com.rhythmmaster.service.impl.UserServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserService Unit Tests")
class UserServiceTest {

    @Mock
    private UserDao userDao;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserServiceImpl userService;

    private List<User> userList;

    @BeforeEach
    void setUp() {
        userList = new ArrayList<>();
        for (long i = 1; i <= 5; i++) {
            User user = new User();
            user.setId(i);
            user.setUsername("user" + i);
            user.setPassword("encodedPass" + i);
            user.setEmail("user" + i + "@example.com");
            user.setRole(i == 1 ? "admin" : "user");
            user.setStatus(1);
            userList.add(user);
        }
    }

    // ==================== List Users Tests ====================

    @Test
    @DisplayName("testGetUserList_Paginated: returns correct page and total")
    void testGetUserList_Paginated() {
        when(userDao.findAllUsers(0, 10)).thenReturn(userList);
        when(userDao.countUsers()).thenReturn(5);

        Map<String, Object> result = userService.listUsers(1, 10, null);

        assertThat(result).isNotNull();
        assertThat(result.get("total")).isEqualTo(5);
        assertThat(result.get("page")).isEqualTo(1);
        assertThat(result.get("pageSize")).isEqualTo(10);
        assertThat(result.get("records")).isInstanceOf(List.class);

        @SuppressWarnings("unchecked")
        List<User> records = (List<User>) result.get("records");
        assertThat(records).hasSize(5);
        // Passwords should be cleared
        records.forEach(u -> assertThat(u.getPassword()).isNull());

        verify(userDao).findAllUsers(0, 10);
        verify(userDao).countUsers();
    }

    @Test
    @DisplayName("testGetUserList_KeywordSearch: filters by keyword")
    void testGetUserList_KeywordSearch() {
        String keyword = "admin";
        List<User> filteredList = Collections.singletonList(userList.get(0));
        when(userDao.searchUsers(keyword, 0, 10)).thenReturn(filteredList);
        when(userDao.countSearchUsers(keyword)).thenReturn(1);

        Map<String, Object> result = userService.listUsers(1, 10, keyword);

        assertThat(result).isNotNull();
        assertThat(result.get("total")).isEqualTo(1);

        @SuppressWarnings("unchecked")
        List<User> records = (List<User>) result.get("records");
        assertThat(records).hasSize(1);
        assertThat(records.get(0).getUsername()).isEqualTo("user1");

        verify(userDao).searchUsers(keyword, 0, 10);
        verify(userDao).countSearchUsers(keyword);
        verify(userDao, never()).findAllUsers(anyInt(), anyInt());
    }

    @Test
    @DisplayName("testGetUserList_EmptyResult: returns empty records")
    void testGetUserList_EmptyResult() {
        when(userDao.findAllUsers(0, 10)).thenReturn(Collections.emptyList());
        when(userDao.countUsers()).thenReturn(0);

        Map<String, Object> result = userService.listUsers(1, 10, null);

        assertThat(result).isNotNull();
        assertThat(result.get("total")).isEqualTo(0);

        @SuppressWarnings("unchecked")
        List<User> records = (List<User>) result.get("records");
        assertThat(records).isEmpty();
    }

    @Test
    @DisplayName("testGetUserList_KeywordWithEmptyResult")
    void testGetUserList_KeywordWithEmptyResult() {
        String keyword = "zzz_nonexistent";
        when(userDao.searchUsers(keyword, 0, 10)).thenReturn(Collections.emptyList());
        when(userDao.countSearchUsers(keyword)).thenReturn(0);

        Map<String, Object> result = userService.listUsers(1, 10, keyword);

        assertThat(result.get("total")).isEqualTo(0);

        @SuppressWarnings("unchecked")
        List<User> records = (List<User>) result.get("records");
        assertThat(records).isEmpty();
    }

    @Test
    @DisplayName("testGetUserList_SecondPage: correct offset calculation")
    void testGetUserList_SecondPage() {
        when(userDao.findAllUsers(20, 10)).thenReturn(Collections.emptyList());
        when(userDao.countUsers()).thenReturn(15);

        Map<String, Object> result = userService.listUsers(3, 10, null);

        assertThat(result.get("page")).isEqualTo(3);
        assertThat(result.get("total")).isEqualTo(15);

        verify(userDao).findAllUsers(20, 10);
    }

    // ==================== Create User Tests ====================

    @Test
    @DisplayName("testCreateUserInfo_Success")
    void testCreateUser_Success() {
        User newUser = new User();
        newUser.setUsername("newuser");
        newUser.setPassword("plainPassword");
        newUser.setEmail("new@example.com");

        when(userDao.findByUsername("newuser")).thenReturn(null);
        when(userDao.findByEmail("new@example.com")).thenReturn(null);
        when(passwordEncoder.encode("plainPassword")).thenReturn("$2a$10$encoded");
        when(userDao.insertUser(any(User.class))).thenReturn(1);

        User result = userService.createUser(newUser);

        assertThat(result).isNotNull();
        assertThat(result.getUsername()).isEqualTo("newuser");
        assertThat(result.getRole()).isEqualTo("user");
        assertThat(result.getStatus()).isEqualTo(1);
        assertThat(result.getPassword()).isNull();

        verify(userDao).findByUsername("newuser");
        verify(userDao).findByEmail("new@example.com");
        verify(passwordEncoder).encode("plainPassword");
        verify(userDao).insertUser(any(User.class));
    }

    // ==================== Update User Tests ====================

    @Test
    @DisplayName("testUpdateUserInfo_Success")
    void testUpdateUser_Success() {
        User existing = userList.get(1); // user2
        existing.setPassword("encodedPass2");

        User update = new User();
        update.setUsername("user2_updated");
        update.setEmail("updated@example.com");

        when(userDao.findById(2L)).thenReturn(existing);
        when(userDao.findByUsername("user2_updated")).thenReturn(null);
        when(userDao.findByEmail("updated@example.com")).thenReturn(null);
        when(userDao.updateUser(any(User.class))).thenReturn(1);

        User updatedUser = new User();
        updatedUser.setId(2L);
        updatedUser.setUsername("user2_updated");
        updatedUser.setEmail("updated@example.com");
        when(userDao.findById(2L)).thenReturn(existing, updatedUser);

        User result = userService.updateUser(2L, update);

        assertThat(result).isNotNull();
        verify(userDao).updateUser(any(User.class));
        verify(userDao, atLeastOnce()).findById(2L);
    }

    @Test
    @DisplayName("testUpdateUser_NotFound: throws BusinessException 404")
    void testUpdateUser_NotFound() {
        when(userDao.findById(999L)).thenReturn(null);

        assertThatThrownBy(() -> userService.updateUser(999L, new User()))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(404);
    }

    // ==================== Delete User Tests ====================

    @Test
    @DisplayName("testDeleteUserInfo_Success")
    void testDeleteUser_Success() {
        User nonAdmin = userList.get(1); // user2, role = "user"
        when(userDao.findById(2L)).thenReturn(nonAdmin);
        when(userDao.deleteUserInfoByUserId(2L)).thenReturn(1);
        when(userDao.deleteUser(2L)).thenReturn(1);

        assertThatNoException().isThrownBy(() -> userService.deleteUser(2L));

        verify(userDao).findById(2L);
        verify(userDao).deleteUserInfoByUserId(2L);
        verify(userDao).deleteUser(2L);
    }

    @Test
    @DisplayName("testDeleteUserInfo_NotFound: throws exception")
    void testDeleteUser_NotFound() {
        when(userDao.findById(999L)).thenReturn(null);

        assertThatThrownBy(() -> userService.deleteUser(999L))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(404);
    }

    @Test
    @DisplayName("testDeleteUser_CannotDeleteLastAdmin")
    void testDeleteUser_CannotDeleteLastAdmin() {
        User admin = userList.get(0); // user1, role = "admin"
        when(userDao.findById(1L)).thenReturn(admin);

        List<User> searchResult = Collections.singletonList(admin);
        when(userDao.searchUsers("admin", 0, 100)).thenReturn(searchResult);

        assertThatThrownBy(() -> userService.deleteUser(1L))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(400);

        verify(userDao).findById(1L);
        verify(userDao).searchUsers("admin", 0, 100);
        verify(userDao, never()).deleteUser(anyLong());
    }

    // ==================== UserInfo CRUD Tests ====================

    @Test
    @DisplayName("testCreateUserInfo_Success")
    void testCreateUserInfo_Success() {
        UserInfo userInfo = new UserInfo();
        userInfo.setUserId(1L);
        userInfo.setName("Test Name");
        userInfo.setAge(25);
        userInfo.setGender("male");

        when(userDao.findById(1L)).thenReturn(userList.get(0));
        when(userDao.findUserInfoByUserId(1L)).thenReturn(null);
        when(userDao.insertUserInfo(any(UserInfo.class))).thenReturn(1);

        UserInfo result = userService.createUserInfo(userInfo);

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo("active");

        verify(userDao).findById(1L);
        verify(userDao).findUserInfoByUserId(1L);
        verify(userDao).insertUserInfo(any(UserInfo.class));
    }

    @Test
    @DisplayName("testCreateUserInfo_UserNotFound: throws BusinessException 404")
    void testCreateUserInfo_UserNotFound() {
        UserInfo userInfo = new UserInfo();
        userInfo.setUserId(999L);
        when(userDao.findById(999L)).thenReturn(null);

        assertThatThrownBy(() -> userService.createUserInfo(userInfo))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(404);
    }

    @Test
    @DisplayName("testUpdateUserInfo_Success")
    void testUpdateUserInfo_Success() {
        UserInfo existing = new UserInfo();
        existing.setUserId(1L);
        existing.setName("Old Name");

        UserInfo update = new UserInfo();
        update.setName("Updated Name");
        update.setAge(30);

        when(userDao.findUserInfoByUserId(1L)).thenReturn(existing);
        when(userDao.updateUserInfo(any(UserInfo.class))).thenReturn(1);
        when(userDao.findUserInfoByUserId(1L)).thenReturn(existing, update);

        UserInfo result = userService.updateUserInfo(1L, update);

        assertThat(result).isNotNull();
        assertThat(result.getName()).isEqualTo("Updated Name");
        verify(userDao).updateUserInfo(any(UserInfo.class));
    }

    @Test
    @DisplayName("testDeleteUserInfo_Success")
    void testDeleteUserInfo_Success() {
        UserInfo existing = new UserInfo();
        existing.setUserId(1L);
        when(userDao.findUserInfoByUserId(1L)).thenReturn(existing);
        when(userDao.deleteUserInfoByUserId(1L)).thenReturn(1);

        assertThatNoException().isThrownBy(() -> userService.deleteUserInfo(1L));

        verify(userDao).findUserInfoByUserId(1L);
        verify(userDao).deleteUserInfoByUserId(1L);
    }

    @Test
    @DisplayName("testDeleteUserInfo_NotFound: throws BusinessException 404")
    void testDeleteUserInfo_NotFound() {
        when(userDao.findUserInfoByUserId(999L)).thenReturn(null);

        assertThatThrownBy(() -> userService.deleteUserInfo(999L))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(404);
    }

    @Test
    @DisplayName("testGetUserInfo_Success")
    void testGetUserInfo_Success() {
        UserInfo expected = new UserInfo();
        expected.setUserId(1L);
        expected.setName("Test User");
        when(userDao.findUserInfoByUserId(1L)).thenReturn(expected);

        UserInfo result = userService.getUserInfo(1L);

        assertThat(result).isNotNull();
        assertThat(result.getName()).isEqualTo("Test User");
    }
}
