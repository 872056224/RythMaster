package com.rhythmmaster.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rhythmmaster.entity.User;
import com.rhythmmaster.entity.dto.*;
import com.rhythmmaster.service.AuthService;
import com.rhythmmaster.exception.BusinessException;
import com.rhythmmaster.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import(GlobalExceptionHandler.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("AuthController MockMvc Tests")
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AuthService authService;

    @MockBean
    private com.rhythmmaster.security.JwtTokenProvider jwtTokenProvider;

    @MockBean
    private com.rhythmmaster.security.UserDetailsServiceImpl userDetailsService;

    @MockBean
    private com.rhythmmaster.security.JwtAuthenticationFilter jwtAuthenticationFilter;

    // ==================== Login Tests ====================

    @Test
    @DisplayName("testLogin_ReturnsToken: POST /api/auth/login -> 200 with token")
    void testLogin_ReturnsToken() throws Exception {
        LoginRequest request = new LoginRequest("testuser", "password123");
        TokenResponse tokenResponse = TokenResponse.builder()
                .token("test-jwt-token-abc123")
                .tokenType("Bearer")
                .expiresIn(86400000L)
                .username("testuser")
                .role("user")
                .build();

        when(authService.login(any(LoginRequest.class))).thenReturn(tokenResponse);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value(containsString("登录成功")))
                .andExpect(jsonPath("$.data.token").value("test-jwt-token-abc123"))
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.username").value("testuser"))
                .andExpect(jsonPath("$.data.role").value("user"));
    }

    @Test
    @DisplayName("testLogin_InvalidCredentials: returns error response")
    void testLogin_InvalidCredentials() throws Exception {
        LoginRequest request = new LoginRequest("testuser", "wrongPassword");
        when(authService.login(any(LoginRequest.class)))
                .thenThrow(new BusinessException(401, "用户名或密码错误"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.message").value(containsString("用户名或密码错误")));
    }

    @Test
    @DisplayName("testLogin_MissingUsername: validation fails")
    void testLogin_MissingUsername() throws Exception {
        String json = "{\"username\":\"\",\"password\":\"password123\"}";

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    // ==================== Register Tests ====================

    @Test
    @DisplayName("testRegister_ReturnsCreated: POST /api/auth/register -> 200 (via ApiResponse)")
    void testRegister_ReturnsCreated() throws Exception {
        RegisterRequest request = new RegisterRequest("newuser", "password123", "new@example.com", "2000-01-01");

        User createdUser = new User();
        createdUser.setId(10L);
        createdUser.setUsername("newuser");
        createdUser.setEmail("new@example.com");
        createdUser.setRole("user");
        createdUser.setStatus(1);
        createdUser.setBirthday(LocalDate.of(2000, 1, 1));

        when(authService.register(any(RegisterRequest.class))).thenReturn(createdUser);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value(containsString("注册成功")))
                .andExpect(jsonPath("$.data.username").value("newuser"))
                .andExpect(jsonPath("$.data.email").value("new@example.com"))
                .andExpect(jsonPath("$.data.password").doesNotExist());
    }

    @Test
    @DisplayName("testRegister_DuplicateUsername: returns error")
    void testRegister_DuplicateUsername() throws Exception {
        RegisterRequest request = new RegisterRequest("existinguser", "password123", "unique@example.com", null);
        when(authService.register(any(RegisterRequest.class)))
                .thenThrow(new BusinessException(400, "用户名已存在"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value(containsString("用户名已存在")));
    }

    @Test
    @DisplayName("testRegister_InvalidEmail: validation fails")
    void testRegister_InvalidEmail() throws Exception {
        String json = "{\"username\":\"testuser\",\"password\":\"password123\",\"email\":\"not-an-email\"}";

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    @DisplayName("testRegister_ShortPassword: validation fails")
    void testRegister_ShortPassword() throws Exception {
        String json = "{\"username\":\"testuser\",\"password\":\"123\",\"email\":\"test@example.com\"}";

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    // ==================== Forgot Password Tests ====================

    @Test
    @DisplayName("testForgotPassword_ReturnsOk: POST /api/auth/forgot-password -> 200")
    void testForgotPassword_ReturnsOk() throws Exception {
        PasswordResetRequest request = new PasswordResetRequest("test@example.com", "newPassword123", "newPassword123");
        doNothing().when(authService).resetPassword(any(PasswordResetRequest.class));

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value(containsString("密码重置成功")));
    }

    @Test
    @DisplayName("testForgotPassword_PasswordMismatch: returns error")
    void testForgotPassword_PasswordMismatch() throws Exception {
        PasswordResetRequest request = new PasswordResetRequest("test@example.com", "newPassword123", "differentPassword");
        doThrow(new BusinessException(400, "新密码与确认密码不一致"))
                .when(authService).resetPassword(any(PasswordResetRequest.class));

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    // ==================== Get Current User Tests ====================

    @Test
    @DisplayName("testGetMe_ReturnsUser: GET /api/auth/me with valid token -> 200")
    void testGetMe_ReturnsUser() throws Exception {
        User user = new User();
        user.setId(1L);
        user.setUsername("testuser");
        user.setEmail("test@example.com");
        user.setRole("user");
        user.setStatus(1);

        when(jwtTokenProvider.getUserIdFromToken("valid-token")).thenReturn(1L);
        when(authService.getCurrentUser(1L)).thenReturn(user);

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer valid-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.username").value("testuser"))
                .andExpect(jsonPath("$.data.password").doesNotExist());
    }

    @Test
    @DisplayName("testGetMe_NoToken: GET /api/auth/me without token still reaches controller")
    void testGetMe_NoToken() throws Exception {
        // Without the security filter chain, the controller receives the request
        // and handles it according to its own logic
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("testGetMe_InvalidToken: GET /api/auth/me with invalid token -> 401")
    void testGetMe_InvalidToken() throws Exception {
        when(jwtTokenProvider.getUserIdFromToken("invalid-token"))
                .thenThrow(new RuntimeException("Invalid token"));

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401));
    }
}
