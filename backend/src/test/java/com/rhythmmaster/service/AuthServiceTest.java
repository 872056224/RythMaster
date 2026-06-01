package com.rhythmmaster.service;

import com.rhythmmaster.dao.UserDao;
import com.rhythmmaster.entity.User;
import com.rhythmmaster.entity.dto.LoginRequest;
import com.rhythmmaster.entity.dto.PasswordResetRequest;
import com.rhythmmaster.entity.dto.RegisterRequest;
import com.rhythmmaster.entity.dto.TokenResponse;
import com.rhythmmaster.exception.BusinessException;
import com.rhythmmaster.security.JwtTokenProvider;
import com.rhythmmaster.service.impl.AuthServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuthService Unit Tests")
class AuthServiceTest {

    @Mock
    private UserDao userDao;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @InjectMocks
    private AuthServiceImpl authService;

    private User normalUser;
    private User disabledUser;

    @BeforeEach
    void setUp() {
        normalUser = new User();
        normalUser.setId(1L);
        normalUser.setUsername("testuser");
        normalUser.setPassword("$2a$10$encodedPasswordHashValueHere");
        normalUser.setEmail("test@example.com");
        normalUser.setRole("user");
        normalUser.setStatus(1);

        disabledUser = new User();
        disabledUser.setId(2L);
        disabledUser.setUsername("disableduser");
        disabledUser.setPassword("$2a$10$encodedDisabledPassword");
        disabledUser.setEmail("disabled@example.com");
        disabledUser.setRole("user");
        disabledUser.setStatus(0);
    }

    // ==================== Login Tests ====================

    @Test
    @DisplayName("testLogin_Success: valid credentials return token")
    void testLogin_Success() {
        LoginRequest request = new LoginRequest("testuser", "correctPassword");
        when(userDao.findByUsername("testuser")).thenReturn(normalUser);
        when(passwordEncoder.matches("correctPassword", normalUser.getPassword())).thenReturn(true);
        when(jwtTokenProvider.generateToken(1L, "testuser", "user")).thenReturn("mocked-jwt-token");
        when(jwtTokenProvider.getExpiration()).thenReturn(86400000L);

        TokenResponse response = authService.login(request);

        assertThat(response).isNotNull();
        assertThat(response.getToken()).isEqualTo("mocked-jwt-token");
        assertThat(response.getTokenType()).isEqualTo("Bearer");
        assertThat(response.getExpiresIn()).isEqualTo(86400000L);
        assertThat(response.getUsername()).isEqualTo("testuser");
        assertThat(response.getRole()).isEqualTo("user");

        verify(userDao).findByUsername("testuser");
        verify(passwordEncoder).matches("correctPassword", normalUser.getPassword());
        verify(jwtTokenProvider).generateToken(1L, "testuser", "user");
    }

    @Test
    @DisplayName("testLogin_WrongPassword: throws BusinessException")
    void testLogin_WrongPassword() {
        LoginRequest request = new LoginRequest("testuser", "wrongPassword");
        when(userDao.findByUsername("testuser")).thenReturn(normalUser);
        when(passwordEncoder.matches("wrongPassword", normalUser.getPassword())).thenReturn(false);

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(401);

        verify(userDao).findByUsername("testuser");
        verify(passwordEncoder).matches("wrongPassword", normalUser.getPassword());
        verify(jwtTokenProvider, never()).generateToken(anyLong(), anyString(), anyString());
    }

    @Test
    @DisplayName("testLogin_DisabledUser: throws BusinessException with code 403")
    void testLogin_DisabledUser() {
        LoginRequest request = new LoginRequest("disableduser", "correctPassword");
        when(userDao.findByUsername("disableduser")).thenReturn(disabledUser);

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(403);

        verify(userDao).findByUsername("disableduser");
        verify(passwordEncoder, never()).matches(anyString(), anyString());
        verify(jwtTokenProvider, never()).generateToken(anyLong(), anyString(), anyString());
    }

    @Test
    @DisplayName("testLogin_UserNotFound: throws BusinessException with code 401")
    void testLogin_UserNotFound() {
        LoginRequest request = new LoginRequest("nonexistent", "password");
        when(userDao.findByUsername("nonexistent")).thenReturn(null);

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(401);

        verify(userDao).findByUsername("nonexistent");
        verify(passwordEncoder, never()).matches(anyString(), anyString());
    }

    // ==================== Register Tests ====================

    @Test
    @DisplayName("testRegister_Success: valid data creates user")
    void testRegister_Success() {
        RegisterRequest request = new RegisterRequest("newuser", "password123", "new@example.com", "2000-01-01");
        when(userDao.findByUsername("newuser")).thenReturn(null);
        when(userDao.findByEmail("new@example.com")).thenReturn(null);
        when(passwordEncoder.encode("password123")).thenReturn("$2a$10$encodedNewPassword");
        when(userDao.insertUser(any(User.class))).thenReturn(1);

        User result = authService.register(request);

        assertThat(result).isNotNull();
        assertThat(result.getUsername()).isEqualTo("newuser");
        assertThat(result.getEmail()).isEqualTo("new@example.com");
        assertThat(result.getRole()).isEqualTo("user");
        assertThat(result.getStatus()).isEqualTo(1);
        assertThat(result.getBirthday()).isEqualTo(LocalDate.of(2000, 1, 1));

        verify(userDao).findByUsername("newuser");
        verify(userDao).findByEmail("new@example.com");
        verify(passwordEncoder).encode("password123");
        verify(userDao).insertUser(any(User.class));
    }

    @Test
    @DisplayName("testRegister_DuplicateUsername: throws BusinessException")
    void testRegister_DuplicateUsername() {
        RegisterRequest request = new RegisterRequest("testuser", "password123", "unique@example.com", null);
        when(userDao.findByUsername("testuser")).thenReturn(normalUser);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(400);

        verify(userDao).findByUsername("testuser");
        verify(userDao, never()).findByEmail(anyString());
        verify(userDao, never()).insertUser(any(User.class));
    }

    @Test
    @DisplayName("testRegister_DuplicateEmail: throws BusinessException")
    void testRegister_DuplicateEmail() {
        RegisterRequest request = new RegisterRequest("uniqueuser", "password123", "test@example.com", null);
        when(userDao.findByUsername("uniqueuser")).thenReturn(null);
        when(userDao.findByEmail("test@example.com")).thenReturn(normalUser);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(400);

        verify(userDao).findByUsername("uniqueuser");
        verify(userDao).findByEmail("test@example.com");
        verify(userDao, never()).insertUser(any(User.class));
    }

    @Test
    @DisplayName("testRegister_InvalidBirthday: throws BusinessException for bad date format")
    void testRegister_InvalidBirthday() {
        RegisterRequest request = new RegisterRequest("newuser2", "password123", "new2@example.com", "not-a-date");
        when(userDao.findByUsername("newuser2")).thenReturn(null);
        when(userDao.findByEmail("new2@example.com")).thenReturn(null);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(400);

        verify(userDao, never()).insertUser(any(User.class));
    }

    // ==================== Forgot Password Tests ====================

    @Test
    @DisplayName("testForgotPassword_Success: updates password")
    void testForgotPassword_Success() {
        PasswordResetRequest request = new PasswordResetRequest("test@example.com", "newPassword123", "newPassword123");
        when(userDao.findByEmail("test@example.com")).thenReturn(normalUser);
        when(passwordEncoder.encode("newPassword123")).thenReturn("$2a$10$encodedNewPassword");
        when(userDao.updatePassword(eq(1L), eq("$2a$10$encodedNewPassword"))).thenReturn(1);

        assertThatNoException().isThrownBy(() -> authService.resetPassword(request));

        verify(userDao).findByEmail("test@example.com");
        verify(passwordEncoder).encode("newPassword123");
        verify(userDao).updatePassword(1L, "$2a$10$encodedNewPassword");
    }

    @Test
    @DisplayName("testForgotPassword_PasswordMismatch: throws BusinessException")
    void testForgotPassword_PasswordMismatch() {
        PasswordResetRequest request = new PasswordResetRequest("test@example.com", "newPassword123", "differentPassword");

        assertThatThrownBy(() -> authService.resetPassword(request))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(400);

        verify(userDao, never()).findByEmail(anyString());
        verify(userDao, never()).updatePassword(anyLong(), anyString());
    }

    @Test
    @DisplayName("testForgotPassword_EmailNotFound: throws BusinessException 404")
    void testForgotPassword_EmailNotFound() {
        PasswordResetRequest request = new PasswordResetRequest("nonexistent@example.com", "newPassword123", "newPassword123");
        when(userDao.findByEmail("nonexistent@example.com")).thenReturn(null);

        assertThatThrownBy(() -> authService.resetPassword(request))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(404);

        verify(userDao).findByEmail("nonexistent@example.com");
        verify(userDao, never()).updatePassword(anyLong(), anyString());
    }

    // ==================== Get Current User Tests ====================

    @Test
    @DisplayName("testGetCurrentUser_Success: returns user with password cleared")
    void testGetCurrentUser_Success() {
        when(userDao.findById(1L)).thenReturn(normalUser);

        User result = authService.getCurrentUser(1L);

        assertThat(result).isNotNull();
        assertThat(result.getUsername()).isEqualTo("testuser");
        assertThat(result.getPassword()).isNull();

        verify(userDao).findById(1L);
    }

    @Test
    @DisplayName("testGetCurrentUser_NotFound: throws BusinessException 404")
    void testGetCurrentUser_NotFound() {
        when(userDao.findById(999L)).thenReturn(null);

        assertThatThrownBy(() -> authService.getCurrentUser(999L))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(404);

        verify(userDao).findById(999L);
    }
}
