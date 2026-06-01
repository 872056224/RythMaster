package com.rhythmmaster.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rhythmmaster.entity.User;
import com.rhythmmaster.exception.GlobalExceptionHandler;
import com.rhythmmaster.security.JwtTokenProvider;
import com.rhythmmaster.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.*;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@Import(GlobalExceptionHandler.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("UserController MockMvc Tests")
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private UserService userService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private com.rhythmmaster.security.UserDetailsServiceImpl userDetailsService;

    @MockBean
    private com.rhythmmaster.security.JwtAuthenticationFilter jwtAuthenticationFilter;

    private Map<String, Object> sampleUserListResponse;
    private User sampleUser;

    @BeforeEach
    void setUp() {
        sampleUserListResponse = new HashMap<>();
        sampleUserListResponse.put("total", 2);
        sampleUserListResponse.put("page", 1);
        sampleUserListResponse.put("pageSize", 10);

        User user1 = new User();
        user1.setId(1L);
        user1.setUsername("admin");
        user1.setEmail("admin@example.com");
        user1.setRole("admin");
        user1.setStatus(1);

        User user2 = new User();
        user2.setId(2L);
        user2.setUsername("user1");
        user2.setEmail("user1@example.com");
        user2.setRole("user");
        user2.setStatus(1);

        sampleUserListResponse.put("records", Arrays.asList(user1, user2));

        sampleUser = new User();
        sampleUser.setId(3L);
        sampleUser.setUsername("newuser");
        sampleUser.setEmail("new@example.com");
        sampleUser.setRole("user");
        sampleUser.setStatus(1);
    }

    @Test
    @DisplayName("GET /api/users?page=1&pageSize=10 -> 200 with paginated data")
    void testGetUsers_ReturnsPaginatedList() throws Exception {
        when(userService.listUsers(1, 10, null)).thenReturn(sampleUserListResponse);

        mockMvc.perform(get("/api/users")
                        .param("page", "1")
                        .param("pageSize", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.pageSize").value(10))
                .andExpect(jsonPath("$.data.records").isArray())
                .andExpect(jsonPath("$.data.records[0].username").value("admin"))
                .andExpect(jsonPath("$.data.records[0].password").doesNotExist());

        verify(userService).listUsers(1, 10, null);
    }

    @Test
    @DisplayName("GET /api/users?keyword=admin -> filtered results")
    void testGetUsers_WithKeyword() throws Exception {
        Map<String, Object> filteredResponse = new HashMap<>();
        filteredResponse.put("total", 1);
        filteredResponse.put("page", 1);
        filteredResponse.put("pageSize", 10);
        User admin = new User();
        admin.setId(1L);
        admin.setUsername("admin");
        admin.setRole("admin");
        filteredResponse.put("records", Collections.singletonList(admin));

        when(userService.listUsers(1, 10, "admin")).thenReturn(filteredResponse);

        mockMvc.perform(get("/api/users")
                        .param("page", "1")
                        .param("pageSize", "10")
                        .param("keyword", "admin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].username").value("admin"));

        verify(userService).listUsers(1, 10, "admin");
    }

    @Test
    @DisplayName("GET /api/users without params -> uses defaults")
    void testGetUsers_DefaultPagination() throws Exception {
        when(userService.listUsers(1, 10, null)).thenReturn(sampleUserListResponse);

        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(userService).listUsers(1, 10, null);
    }

    @Test
    @DisplayName("POST /api/users -> 200 with created user")
    void testCreateUser_Success() throws Exception {
        when(userService.createUser(any(User.class))).thenReturn(sampleUser);

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value(containsString("创建成功")))
                .andExpect(jsonPath("$.data.username").value("newuser"));

        verify(userService).createUser(any(User.class));
    }

    @Test
    @DisplayName("PUT /api/users/{id} -> 200 with updated user")
    void testUpdateUser_Success() throws Exception {
        User updateData = new User();
        updateData.setUsername("updateduser");

        User updated = new User();
        updated.setId(1L);
        updated.setUsername("updateduser");

        when(userService.updateUser(eq(1L), any(User.class))).thenReturn(updated);

        mockMvc.perform(put("/api/users/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateData)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.username").value("updateduser"));

        verify(userService).updateUser(eq(1L), any(User.class));
    }

    @Test
    @DisplayName("DELETE /api/users/{id} -> 200")
    void testDeleteUser_Success() throws Exception {
        doNothing().when(userService).deleteUser(1L);

        mockMvc.perform(delete("/api/users/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value(containsString("删除成功")));

        verify(userService).deleteUser(1L);
    }

    @Test
    @DisplayName("GET /api/users/{userId}/info -> 200 with user info")
    void testGetUserInfo() throws Exception {
        com.rhythmmaster.entity.UserInfo info = new com.rhythmmaster.entity.UserInfo();
        info.setUserId(1L);
        info.setName("John Doe");
        info.setAge(30);
        when(userService.getUserInfo(anyLong())).thenReturn(info);

        mockMvc.perform(get("/api/users/1/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.name").value("John Doe"))
                .andExpect(jsonPath("$.data.age").value(30));

        verify(userService).getUserInfo(anyLong());
    }

    @Test
    @DisplayName("PUT /api/users/info/1 -> 200 with updated info")
    void testUpdateUserInfo() throws Exception {
        com.rhythmmaster.entity.UserInfo info = new com.rhythmmaster.entity.UserInfo();
        info.setUserId(1L);
        info.setName("John Updated");
        info.setAge(31);
        when(userService.updateUserInfo(eq(1L), any(com.rhythmmaster.entity.UserInfo.class))).thenReturn(info);

        mockMvc.perform(put("/api/users/1/info")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(info)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.name").value("John Updated"));

        verify(userService).updateUserInfo(eq(1L), any(com.rhythmmaster.entity.UserInfo.class));
    }
}
