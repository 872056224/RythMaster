package com.rhythmmaster.controller;

import com.rhythmmaster.entity.User;
import com.rhythmmaster.entity.UserInfo;
import com.rhythmmaster.entity.dto.ApiResponse;
import com.rhythmmaster.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    /**
     * Get paginated user list (supports keyword search).
     */
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> listUsers(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) String keyword) {
        Map<String, Object> result = userService.listUsers(page, pageSize, keyword);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    /**
     * Get paginated user info list (supports keyword search).
     */
    @GetMapping("/info")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> listUserInfo(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) String keyword) {
        Map<String, Object> result = userService.listUserInfo(page, pageSize, keyword);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    /**
     * Create a new user.
     */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<User>> createUser(@RequestBody User user) {
        User created = userService.createUser(user);
        return ResponseEntity.ok(ApiResponse.success("创建成功", created));
    }

    /**
     * Update an existing user.
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<User>> updateUser(
            @PathVariable Long id,
            @RequestBody User user) {
        User updated = userService.updateUser(id, user);
        updated.setPassword(null);
        return ResponseEntity.ok(ApiResponse.success("更新成功", updated));
    }

    /**
     * Delete a user.
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteUser(@PathVariable Long id) {
        userService.deleteUser(id);
        return ResponseEntity.ok(ApiResponse.success("删除成功", null));
    }

    /**
     * Get user info by user ID.
     */
    @GetMapping("/{userId}/info")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<UserInfo>> getUserInfo(@PathVariable Long userId) {
        UserInfo userInfo = userService.getUserInfo(userId);
        return ResponseEntity.ok(ApiResponse.success(userInfo));
    }

    /**
     * Create user info for a user.
     */
    @PostMapping("/info")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<UserInfo>> createUserInfo(@RequestBody UserInfo userInfo) {
        UserInfo created = userService.createUserInfo(userInfo);
        return ResponseEntity.ok(ApiResponse.success("创建成功", created));
    }

    /**
     * Update user info for a user.
     */
    @PutMapping("/{userId}/info")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<UserInfo>> updateUserInfo(
            @PathVariable Long userId,
            @RequestBody UserInfo userInfo) {
        UserInfo updated = userService.updateUserInfo(userId, userInfo);
        return ResponseEntity.ok(ApiResponse.success("更新成功", updated));
    }

    /**
     * Delete user info for a user.
     */
    @DeleteMapping("/{userId}/info")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteUserInfo(@PathVariable Long userId) {
        userService.deleteUserInfo(userId);
        return ResponseEntity.ok(ApiResponse.success("删除成功", null));
    }

    /**
     * Reset user password to default "12345678".
     */
    @PutMapping("/{id}/reset-password")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> resetPassword(@PathVariable Long id) {
        userService.resetPassword(id);
        return ResponseEntity.ok(ApiResponse.success("密码已重置为12345678", null));
    }
}
