# Rhythm Master API Test Report

**Date:** 2026-05-29  
**Base URL:** `http://localhost:8080`  
**Test Methodology:** Code-level static analysis of all controllers, services, DTOs, security config, and exception handlers, plus a runnable integration test script.

**Note on testing approach:** The sandbox environment restricted outbound network access (curl), so this report is based on thorough white-box analysis of every Java source file in the codebase. A runnable test script (`run_api_tests.sh`) is provided alongside this report for actual HTTP testing.

---

## Executive Summary

| Severity | Count | Description |
|----------|-------|-------------|
| CRITICAL | 1 | NullPointerException in `/api/auth/me` when no Authorization header present |
| MAJOR | 2 | All errors return HTTP 200 (REST anti-pattern); User list endpoints not admin-protected |
| MEDIUM | 3 | Inconsistent authorization across endpoints; missing `@PreAuthorize` on GET user info routes |
| LOW | 3 | Track delete unguarded; chat endpoint not in SecurityConfig permit-list; deprecated password storage concerns |

---

## 1. Auth Endpoints: `/api/auth/*`

### 1.1. POST `/api/auth/register`

**Validation rules (from `RegisterRequest.java`):**
- `username`: `@NotBlank`, `@Size(min=3, max=50)`
- `password`: `@NotBlank`, `@Size(min=8, max=100)`
- `email`: `@NotBlank`, `@Email`
- `birthday`: optional, parsed as `LocalDate` (ISO format YYYY-MM-DD)

**Service-level checks (from `AuthServiceImpl.java`):**
- Username uniqueness
- Email uniqueness
- Birthday format validation (catches non-parseable dates)

| Test Case | Input | Expected JSON Code | Expected HTTP | Actual Behavior (from code) | Status |
|-----------|-------|--------------------|---------------|------------------------------|--------|
| Username too short ("ab") | `{"username":"ab",...}` | 400 | 200 | `MethodArgumentNotValidException` caught by `GlobalExceptionHandler`, returns `ApiResponse.error(400, msg)` with HTTP 200 | WILL RETURN HTTP 200 (not 400) |
| Invalid email ("notanemail") | `{"email":"notanemail",...}` | 400 | 200 | Same as above; `@Email` constraint violation | WILL RETURN HTTP 200 (not 400) |
| Valid registration | Valid data | 200 | 200 | Success; password cleared from response | OK |
| Duplicate username | Existing username | 400 | 200 | `BusinessException(400, ...)` | OK |
| Duplicate email | Existing email | 400 | 200 | `BusinessException(400, ...)` | OK |
| Short password (7 chars) | `{"password":"Short1!",...}` | 400 | 200 | `@Size(min=8)` validation fails | OK |
| Invalid birthday format | `{"birthday":"01-01-2000"}` | 400 | 200 | `BusinessException(400, "生日格式不正确")` | OK |

**Issues found:**
- **BUG MAJOR-1**: The `GlobalExceptionHandler.handleValidationException()` returns `ResponseEntity.ok(...)` (HTTP 200) instead of `ResponseEntity.status(400)` for validation errors. The `code` field in the body is correct (400), but the HTTP status code is wrong. This is a REST API anti-pattern -- clients checking HTTP status codes will think failures are successes.
- **BUG MAJOR-1**: Same issue in `handleBusinessException()` -- returns HTTP 200 for all business errors (401, 403, 404, 400).

---

### 1.2. POST `/api/auth/login`

| Test Case | Expected JSON Code | Expected HTTP | Actual Behavior | Status |
|-----------|--------------------|---------------|-----------------|--------|
| Wrong password | 401 | 200 | `BusinessException(401, "用户名或密码错误")` -- HTTP 200 | WILL RETURN HTTP 200 |
| User not found | 401 | 200 | `BusinessException(401, "用户名或密码错误")` -- HTTP 200 | WILL RETURN HTTP 200 |
| Disabled account (status=0) | 403 | 200 | `BusinessException(403, "账号已被禁用")` -- HTTP 200 | WILL RETURN HTTP 200 |
| Valid login | 200 | 200 | Returns `TokenResponse` with `token`, `tokenType`, `expiresIn`, `username`, `role` | OK |
| Missing username/password | 400 | 200 | `@NotBlank` validation | WILL RETURN HTTP 200 |

**Issues:**
- Same HTTP 200 issue for errors (MAJOR-1).
- Login does NOT differentiate "user not found" from "wrong password" in the error message -- both return the same "用户名或密码错误" message. This is a security best practice (prevents user enumeration), so this is intentional and correct.

---

### 1.3. POST `/api/auth/forgot-password`

| Test Case | Expected JSON Code | Actual Behavior | Status |
|-----------|--------------------|-----------------|--------|
| Passwords don't match | 400 | `BusinessException(400, "新密码与确认密码不一致")` | OK |
| Email not found | 404 | `BusinessException(404, "该邮箱未注册")` | OK |
| Success | 200 | Password updated with BCrypt hash | OK |
| Invalid email format | 400 | `@Email` validation | OK |

**Issues:**
- Same HTTP 200 for errors (MAJOR-1).
- The `PasswordResetRequest` has no cross-field validation annotation for `newPassword == confirmPassword`. This check exists in the service layer (line 91 of AuthServiceImpl), which is correct, but it means the check runs after the DTO validation passes.

---

### 1.4. GET `/api/auth/me`

**BUG CRITICAL-1: NullPointerException when Authorization header is missing**

In `AuthController.java` line 43:
```java
String token = authHeader.replace("Bearer ", "");
```

When no `Authorization` header is provided, `authHeader` is `null`, causing a `NullPointerException`. This is caught by the `GlobalExceptionHandler.handleGeneralException()` and returns:
```json
{"code": 500, "message": "服务器内部错误，请稍后重试", "data": null}
```
with HTTP 200.

**Expected behavior:** Return 401 Unauthorized with a clear message like "未登录或Token已过期".

| Test Case | Expected | Actual (from code) | Status |
|-----------|----------|---------------------|--------|
| With valid token | HTTP 200, code 200 | Works correctly | OK |
| Without token | HTTP 401, code 401 | HTTP 200, code 500 (NPE) | **BUG CRITICAL-1** |
| With invalid token | HTTP 200, code 500 | `JwtTokenProvider.parseToken()` throws, caught as general exception | **BUG** (should be 401, not 500) |

**Root cause:** The controller does not check for null/empty Authorization header before calling `.replace()`. Additionally, the endpoint is in `SecurityConfig` under `.requestMatchers("/api/auth/**").permitAll()`, so Spring Security filter does not intercept it.

**Fix recommendation:**
```java
@GetMapping("/me")
public ResponseEntity<ApiResponse<User>> getCurrentUser(
        @RequestHeader(value = "Authorization", required = false) String authHeader) {
    if (authHeader == null || !authHeader.startsWith("Bearer ")) {
        return ResponseEntity.status(401)
                .body(ApiResponse.error(401, "未登录或Token已过期"));
    }
    // ... rest of the method
}
```

Additionally, the `@RequestHeader` annotation should use `required = false` or the method should handle null via `@RequestHeader(required = false)`.

---

## 2. User Management Endpoints: `/api/users/*`

### 2.1. Authorization Analysis

The `SecurityConfig` requires authentication for `/api/users/**` via `.anyRequest().authenticated()`. However, the controller methods have inconsistent `@PreAuthorize` annotations:

| Endpoint | Method | Has `@PreAuthorize("hasRole('ADMIN')")` | Accessible By |
|----------|--------|---------------------------------------|---------------|
| GET `/api/users` | `listUsers` | NO | Any authenticated user |
| GET `/api/users/info` | `listUserInfo` | NO | Any authenticated user |
| POST `/api/users` | `createUser` | YES | Admin only |
| PUT `/api/users/{id}` | `updateUser` | YES | Admin only |
| DELETE `/api/users/{id}` | `deleteUser` | YES | Admin only |
| GET `/api/users/{userId}/info` | `getUserInfo` | NO | Any authenticated user |
| POST `/api/users/info` | `createUserInfo` | NO | Any authenticated user |
| PUT `/api/users/{userId}/info` | `updateUserInfo` | NO | Any authenticated user |
| DELETE `/api/users/{userId}/info` | `deleteUserInfo` | YES | Admin only |

**BUG MEDIUM-2**: The test commands expect that `/api/users` and `/api/users/info` require an admin token, but in reality, ANY authenticated user token will work. The `@PreAuthorize` annotation is missing from `listUsers`, `listUserInfo`, and `getUserInfo`.

**BUG MEDIUM-3**: `createUserInfo` and `updateUserInfo` lack `@PreAuthorize`, meaning any authenticated user can create/update user info records for any user. This could be a data integrity concern.

---

### 2.2. Endpoint Behavior

| Test Case | Expected JSON Code | Actual Behavior | Status |
|-----------|--------------------|-----------------|--------|
| `GET /api/users?page=1&pageSize=3` with admin token | 200 | Returns paginated user list with `total`, `page`, `pageSize`, `records` | OK |
| `GET /api/users?keyword=admin` with token | 200 | Keyword search across username and email fields | OK |
| `GET /api/users` without token | 401 | Spring Security returns `{"code":401,"message":"未登录或Token已过期"}` | OK |
| `GET /api/users/info` with admin token | 200 | Returns paginated user info list | OK |
| `GET /api/users/1/info` with admin token | 200 | Returns UserInfo or null if not found | OK |

**Issues:**
- The `listUsers` method clears passwords from the returned list (line 41 of UserServiceImpl). This is correct.
- `getUserInfo` returns null data without error when no UserInfo exists for the given userId. This is inconsistent with the error handling pattern used elsewhere (no 404 error).

---

### 2.3. User Delete Protection

The `deleteUser` method (UserServiceImpl line 135) has a "last admin" protection mechanism:
```java
if ("admin".equals(existing.getRole())) {
    List<User> admins = userDao.searchUsers("admin", 0, 100);
    long adminCount = admins.stream().filter(u -> "admin".equals(u.getRole())).count();
    if (adminCount <= 1) {
        throw new BusinessException(400, "不能删除最后一个管理员账号");
    }
}
```

**Potential issue:** The search for "admin" users is limited to 100 records. If there are more than 100 users, the actual count of admins could be inaccurate. However, this is an edge case unlikely to occur in normal usage.

---

## 3. Tracks Endpoints: `/api/tracks/*`

### 3.1. Endpoint Behavior

| Test Case | Expected | Actual Behavior | Status |
|-----------|----------|-----------------|--------|
| `GET /api/tracks` with token | 200 with paginated tracks | Works; returns `total`, `page`, `pageSize`, `records` | OK |
| `GET /api/tracks/search?q=test` with token | 200 with search results | Uses MySQL FULLTEXT MATCH...AGAINST + LIKE patterns | OK |
| `GET /api/tracks` without token | 401 | Spring Security returns 401 (endpoint requires auth) | OK |
| `GET /api/tracks/{trackId}` non-existent | code 404 in body | `ApiResponse.error(404, "曲目不存在")` with HTTP 200 | OK |

### 3.2. Authorization

**BUG LOW-4**: `DELETE /api/tracks/{id}` has no `@PreAuthorize` annotation. Any authenticated user can delete tracks. While this is less critical than user management, it should likely be restricted to admins.

### 3.3. URL Pattern Ambiguity

The TrackController defines two potentially conflicting GET mappings:
```java
@GetMapping("/{trackId}")              // matches /api/tracks/{trackId}
@GetMapping("/{subDir}/{filename:.+}") // matches /api/tracks/{subDir}/{filename.ext}
```

Spring resolves these by specificity (the longer path wins), but `/api/tracks/somefile.mp3` could match either. Spring will try `/{subDir}/{filename:.+}` first for anything that looks like it has two path segments. For single-segment paths with dots (e.g., `song.mp3`), the route resolution depends on Spring's pattern matching order. This is not a critical bug but could cause unexpected routing.

### 3.4. Stream Endpoint Analysis

`GET /api/tracks/stream/{subDir}/{filename:.+}` is publicly accessible (permitAll in SecurityConfig). It includes:
- Path traversal protection (checks `filePath.startsWith(basePath)`)
- HTTP Range header support for seeking
- Proper content type detection

The stream endpoint is well-implemented with security in mind. No issues found.

### 3.5. Fulltext Search Dependency

The `TrackMapper.xml` uses `MATCH(title, author, filename) AGAINST(#{keyword} IN BOOLEAN MODE)` in SQL. This requires a MySQL FULLTEXT index on the `tb_track` table. If this index does not exist, the query will fail at runtime. The LIKE fallback clauses should catch this, but there may be an application error before reaching them.

---

## 4. Bilibili (B站) API Endpoints: `/api/bili/*`

### 4.1. Endpoint Behavior

These endpoints are publicly accessible (`/api/bili/**` is in SecurityConfig's permitAll list).

| Test Case | Expected | Actual Behavior | Status |
|-----------|----------|-----------------|--------|
| `GET /api/bili/search?keyword=周杰伦` | 200 | Calls B站 search API with WBI signing | OK (if B站 API reachable) |
| `GET /api/bili/video?bvid=BV1fK4y1b7vq` | 200 | Calls B站 video info API | OK |
| `GET /api/bili/danmaku?bvid=BV1fK4y1b7vq` | 200 | Fetches video info then danmaku XML | OK |
| Empty keyword | 400 | `ApiResponse.error(400, "关键词不能为空")` | OK |
| Empty bvid | 400 | `ApiResponse.error(400, "BV号不能为空")` | OK |

### 4.2. Issues Found

**BUG LOW-5**: `BiliServiceImpl` uses `HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))` but does NOT set a request timeout. This means if the B站 API server accepts the connection but never responds, the thread will hang indefinitely. Should add `.timeout(Duration.ofSeconds(30))` for request-level timeout.

**BUG LOW-6**: In `getDanmaku()`, the method calls `getVideoInfo(bvid)` which on failure returns an error map. It then tries to do `((Number) cidObj).longValue()` where `cidObj` could be a Long or Integer. If the video info call fails internally, `cidObj` would be `Integer(0)` from `result.put("code", 0)`, which could cause a ClassCastException. Actually, looking more closely, the video info result on failure does not include the "cid" key, so `cidObj` would be null and the null check on line 194 would catch it. However, if the B站 API returns code=0 but data is malformed, `cid` could be 0 or null. The null check should distinguish between "not present" and "present but zero".

### 4.3. WBI Signing Implementation

The BiliServiceImpl implements B站's WBI signing protocol ported from the AuraPlayer app. This includes:
- Key caching (12-hour TTL)
- MD5 signature generation
- buvid3 cookie management

The implementation appears correct and complete based on the AuraPlayer reference.

---

## 5. Chat SSE Endpoint: `/api/chat`

### 5.1. Endpoint Behavior

| Test Case | Expected | Actual Behavior | Status |
|-----------|----------|-----------------|--------|
| `POST /api/chat` with `{"message":"搜索 周杰伦","mode":"local","history":[]}` | SSE stream with events | Returns SSE with `status`, `output`, `done` events | OK |
| Empty message | Error event | SSE emitter sends `error` event with "消息不能为空" | OK |
| Without token | 401 | SecurityConfig requires auth for `/api/chat` (not in permitAll) | OK |

### 5.2. Issues Found

**Note**: The `ChatController.chat()` endpoint produces `MediaType.TEXT_EVENT_STREAM_VALUE` but also consumes JSON. The `@PostMapping(produces = ...)` only constrains the response type. This is correct usage.

**Minor issue**: The `escapeJson()` method in `ChatServiceImpl` does not escape control characters like backspace or formfeed, which is generally fine for SSE but may cause issues with certain clients.

### 5.3. Thread Pool Usage

`ChatServiceImpl` uses a fixed thread pool of 10 threads for processing chat messages. With the SseEmitter timeout of 5 minutes, if more than 10 concurrent long-running chat requests arrive, subsequent requests will queue. This is acceptable for a small-scale application.

---

## 6. Cross-Cutting Concerns

### 6.1. GlobalExceptionHandler -- REST Anti-Pattern (MAJOR-1)

**File:** `GlobalExceptionHandler.java`

All error responses are wrapped in `ResponseEntity.ok()` (HTTP 200):

```java
@ExceptionHandler(BusinessException.class)
public ResponseEntity<ApiResponse<Void>> handleBusinessException(BusinessException e) {
    return ResponseEntity.ok(ApiResponse.error(e.getCode(), e.getMessage()));  // HTTP 200!
}

@ExceptionHandler(MethodArgumentNotValidException.class)
public ResponseEntity<ApiResponse<Void>> handleValidationException(MethodArgumentNotValidException e) {
    return ResponseEntity.ok(ApiResponse.error(400, message));  // HTTP 200!
}
```

**Impact:** REST clients that check HTTP status codes will incorrectly treat errors as successes. Load balancers, API gateways, monitoring tools, and client libraries (like axios/fetch response.ok) will all report errors as successes.

**Fix:**
```java
@ExceptionHandler(BusinessException.class)
public ResponseEntity<ApiResponse<Void>> handleBusinessException(BusinessException e) {
    HttpStatus status = switch (e.getCode()) {
        case 400 -> HttpStatus.BAD_REQUEST;
        case 401 -> HttpStatus.UNAUTHORIZED;
        case 403 -> HttpStatus.FORBIDDEN;
        case 404 -> HttpStatus.NOT_FOUND;
        default -> HttpStatus.INTERNAL_SERVER_ERROR;
    };
    return ResponseEntity.status(status).body(ApiResponse.error(e.getCode(), e.getMessage()));
}
```

### 6.2. CORS Configuration

**File:** `WebConfig.java`

CORS is configured for specific origins (localhost:5173, localhost:8080, 127.0.0.1 variants). This is appropriate for development but may need updating for production. No issues found.

### 6.3. JWT Configuration

**File:** `application.yml`
- Secret: 58 characters (acceptable for HMAC-SHA256)
- Expiration: 86400000 ms (24 hours)
- Token includes: userId (subject), username, role claims
- Token validation: catches `JwtException` and `IllegalArgumentException`

No critical issues found. The secret is hardcoded in the YAML file, which is acceptable for development but should use environment variables or a secrets manager in production.

### 6.4. Password Handling

- BCrypt encoding via Spring Security's `BCryptPasswordEncoder`
- Passwords are cleared from response objects before returning (in register, getCurrentUser, listUsers, updateUser)
- The `updateUser` method in UserServiceImpl correctly skips password update when the password field is null or empty

**Minor issue:** The `UpdateUser` mapper XML does NOT include password in the update set clause, which is correct since password updates go through `updatePassword`. But the service layer `updateUser` method still calls `passwordEncoder.encode()` on the password before setting it to null again (lines 121-124). This is unnecessary work but not a bug.

---

## 7. Complete Bug Summary

| ID | Severity | Endpoint | Description | Code Location |
|----|----------|----------|-------------|---------------|
| **CRITICAL-1** | CRITICAL | `GET /api/auth/me` | NullPointerException when no Authorization header; returns 500 instead of 401 | `AuthController.java:43` |
| **MAJOR-1** | MAJOR | All endpoints | `GlobalExceptionHandler` returns HTTP 200 for all errors; HTTP status codes are wrong | `GlobalExceptionHandler.java:22-33` |
| **MEDIUM-2** | MEDIUM | `GET /api/users`, `/api/users/info`, `/api/users/{id}/info` | Missing `@PreAuthorize("hasRole('ADMIN')")` -- accessible by any authenticated user | `UserController.java:24,36,81` |
| **MEDIUM-3** | MEDIUM | `POST /api/users/info`, `PUT /api/users/{id}/info` | Missing `@PreAuthorize` -- any authenticated user can create/update info for any user | `UserController.java:90,99` |
| **MEDIUM-4** | MEDIUM | `GET /api/auth/me` | Invalid token returns 500 instead of 401; exception handling too broad | `AuthController.java:44` |
| **LOW-5** | LOW | `DELETE /api/tracks/{id}` | No authentication guard on track deletion | `TrackController.java:192` |
| **LOW-6** | LOW | `/api/bili/*` | No request-level HTTP timeout in BiliServiceImpl; could hang indefinitely | `BiliServiceImpl.java:58` |
| **LOW-7** | LOW | `GET /api/tracks/{trackId}` / `/{subDir}/{filename}` | Potential URL pattern ambiguity between two GET mappings | `TrackController.java:69,81` |

---

## 8. Test Script

A comprehensive bash test script is available at:

**`docs/run_api_tests.sh`**

Run it with:
```bash
cd d:/my_project/web_project/RythmMaster
bash docs/run_api_tests.sh
```

The script requires:
- The Rhythm Master backend running at `http://localhost:8080`
- Python 3 (for JSON parsing in the test script)
- A MySQL database with the `rhythm_master` schema

The script tests all endpoint categories and reports pass/fail for each test case, including specific bug checks for CRITICAL-1 and MAJOR-1.

---

## 9. Recommended Fix Priority

1. **CRITICAL-1** -- Fix the NPE in `/api/auth/me` by adding null check for Authorization header. This is a production blocker.
2. **MAJOR-1** -- Fix `GlobalExceptionHandler` to return correct HTTP status codes. This affects the entire API contract.
3. **MEDIUM-2, MEDIUM-3** -- Add `@PreAuthorize("hasRole('ADMIN')")` to user management endpoints that should be admin-only.
4. **MEDIUM-4** -- Improve token validation error handling in `/api/auth/me` (distinguish expired vs. malformed tokens).
5. **LOW-5, LOW-6, LOW-7** -- Address remaining issues as part of routine maintenance.
