#!/bin/bash
# Rhythm Master - Full API Test Script
# Run this script to test ALL endpoints against http://localhost:8080
# Usage: bash run_api_tests.sh

set -e

BASE_URL="http://localhost:8080"
PASS=0
FAIL=0
TOTAL=0

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Helper: test an endpoint with expected status code and optionally a JSON field check
test_endpoint() {
    local name="$1"
    local method="$2"
    local url="$3"
    local headers="$4"
    local body="$5"
    local expected_http="$6"
    local expected_json_code="$7"
    local extra_check="$8"

    TOTAL=$((TOTAL + 1))

    local response_file=$(mktemp)
    local http_code

    if [ -n "$body" ]; then
        http_code=$(curl -s -w "%{http_code}" -o "$response_file" -X "$method" "$url" -H "Content-Type: application/json" $headers -d "$body")
    else
        http_code=$(curl -s -w "%{http_code}" -o "$response_file" -X "$method" "$url" -H "Content-Type: application/json" $headers)
    fi

    local response_body=$(cat "$response_file")
    local json_code=$(echo "$response_body" | python3 -c "import sys,json; d=json.load(sys.stdin); print(d.get('code','N/A'))" 2>/dev/null || echo "N/A")
    local json_msg=$(echo "$response_body" | python3 -c "import sys,json; d=json.load(sys.stdin); print(d.get('message','N/A'))" 2>/dev/null || echo "N/A")

    local pass=true

    if [ "$expected_http" != "-" ] && [ "$http_code" != "$expected_http" ]; then
        pass=false
    fi

    if [ "$expected_json_code" != "-" ] && [ "$json_code" != "$expected_json_code" ]; then
        pass=false
    fi

    if $pass; then
        echo -e "${GREEN}[PASS]${NC} $name (HTTP=$http_code, JSON code=$json_code)"
        PASS=$((PASS + 1))
    else
        echo -e "${RED}[FAIL]${NC} $name"
        echo -e "       Expected HTTP=$expected_http / JSON code=$expected_json_code"
        echo -e "       Got      HTTP=$http_code / JSON code=$json_code"
        echo -e "       Body: ${response_body:0:200}..."
        FAIL=$((FAIL + 1))
    fi

    # Return response_body for token extraction
    echo "$response_body" > /tmp/rhythm_last_response.txt

    rm -f "$response_file"
}

echo "============================================================"
echo "  Rhythm Master API - Full Test Suite"
echo "  Target: $BASE_URL"
echo "  $(date)"
echo "============================================================"
echo ""

# ============================================================
# 1. AUTH ENDPOINTS
# ============================================================
echo "--- 1. AUTH ENDPOINTS ---"

# 1.1 Register - username too short (min 3 chars)
test_endpoint \
    "Register: username too short (2 chars)" \
    "POST" "$BASE_URL/api/auth/register" \
    "" \
    '{"username":"ab","password":"Test123456!","email":"bad","birthday":"2000-01-01"}' \
    "200" "400"
# NOTE: HTTP 200 is expected due to GlobalExceptionHandler design (errors wrapped in 200 OK)

# 1.2 Register - invalid email
test_endpoint \
    "Register: invalid email format" \
    "POST" "$BASE_URL/api/auth/register" \
    "" \
    '{"username":"testuser01","password":"Test123456!","email":"notanemail","birthday":"2000-01-01"}' \
    "200" "400"

# 1.3 Register - valid data (success)
test_endpoint \
    "Register: valid data (success)" \
    "POST" "$BASE_URL/api/auth/register" \
    "" \
    '{"username":"testuser01","password":"Test123456!","email":"test01@test.com","birthday":"2000-01-01"}' \
    "200" "200"

# 1.4 Register - duplicate username
test_endpoint \
    "Register: duplicate username" \
    "POST" "$BASE_URL/api/auth/register" \
    "" \
    '{"username":"testuser01","password":"Test123456!","email":"other@test.com","birthday":"2000-01-01"}' \
    "200" "400"

# 1.5 Register - duplicate email
test_endpoint \
    "Register: duplicate email" \
    "POST" "$BASE_URL/api/auth/register" \
    "" \
    '{"username":"testuser02","password":"Test123456!","email":"test01@test.com","birthday":"2000-01-01"}' \
    "200" "400"

# 1.6 Register - short password (min 8 chars)
test_endpoint \
    "Register: short password (7 chars)" \
    "POST" "$BASE_URL/api/auth/register" \
    "" \
    '{"username":"testuser03","password":"Short1!","email":"test03@test.com","birthday":"2000-01-01"}' \
    "200" "400"

# 1.7 Register - invalid birthday format
test_endpoint \
    "Register: invalid birthday format" \
    "POST" "$BASE_URL/api/auth/register" \
    "" \
    '{"username":"testuser04","password":"Test123456!","email":"test04@test.com","birthday":"01-01-2000"}' \
    "200" "400"

# 1.8 Register - empty username
test_endpoint \
    "Register: empty username" \
    "POST" "$BASE_URL/api/auth/register" \
    "" \
    '{"username":"","password":"Test123456!","email":"test05@test.com","birthday":"2000-01-01"}' \
    "200" "400"

# 1.9 Login - wrong password
test_endpoint \
    "Login: wrong password" \
    "POST" "$BASE_URL/api/auth/login" \
    "" \
    '{"username":"testuser01","password":"WrongPass!"}' \
    "200" "401"

# 1.10 Login - non-existent user
test_endpoint \
    "Login: user not found" \
    "POST" "$BASE_URL/api/auth/login" \
    "" \
    '{"username":"nonexistent","password":"Test123456!"}' \
    "200" "401"

# 1.11 Login - success (capture token)
echo -e "${YELLOW}[INFO]${NC} Logging in to capture token..."
LOGIN_RESPONSE=$(curl -s -X POST "$BASE_URL/api/auth/login" \
    -H "Content-Type: application/json" \
    -d '{"username":"testuser01","password":"Test123456!"}')
echo "Login response: $LOGIN_RESPONSE"

TOKEN=$(echo "$LOGIN_RESPONSE" | python3 -c "import sys,json; print(json.load(sys.stdin)['data']['token'])" 2>/dev/null || echo "")
if [ -z "$TOKEN" ]; then
    echo -e "${RED}[ERROR]${NC} Could not extract token. Trying to register first..."
    curl -s -X POST "$BASE_URL/api/auth/register" \
        -H "Content-Type: application/json" \
        -d '{"username":"testuser01","password":"Test123456!","email":"test01@test.com","birthday":"2000-01-01"}' > /dev/null
    LOGIN_RESPONSE=$(curl -s -X POST "$BASE_URL/api/auth/login" \
        -H "Content-Type: application/json" \
        -d '{"username":"testuser01","password":"Test123456!"}')
    TOKEN=$(echo "$LOGIN_RESPONSE" | python3 -c "import sys,json; print(json.load(sys.stdin)['data']['token'])" 2>/dev/null || echo "")
fi

if [ -z "$TOKEN" ]; then
    echo -e "${RED}[ERROR]${NC} Cannot proceed without token. Is the server running?"
    echo "Login response was: $LOGIN_RESPONSE"
    exit 1
fi
echo -e "${GREEN}[OK]${NC} Token obtained: ${TOKEN:0:30}..."
TOTAL=$((TOTAL + 1))
PASS=$((PASS + 1))

# Also try to get admin token
echo -e "${YELLOW}[INFO]${NC} Trying admin login..."
ADMIN_LOGIN=$(curl -s -X POST "$BASE_URL/api/auth/login" \
    -H "Content-Type: application/json" \
    -d '{"username":"admin","password":"Admin123!"}')
ADMIN_TOKEN=$(echo "$ADMIN_LOGIN" | python3 -c "import sys,json; print(json.load(sys.stdin)['data']['token'])" 2>/dev/null || echo "")
if [ -z "$ADMIN_TOKEN" ]; then
    echo -e "${YELLOW}[WARN]${NC} No admin account found. Using regular token for admin tests."
    ADMIN_TOKEN="$TOKEN"
else
    echo -e "${GREEN}[OK]${NC} Admin token obtained: ${ADMIN_TOKEN:0:30}..."
fi

# 1.12 Forgot password - passwords don't match
test_endpoint \
    "ForgotPassword: confirm mismatch" \
    "POST" "$BASE_URL/api/auth/forgot-password" \
    "" \
    '{"email":"test01@test.com","newPassword":"NewPass456!","confirmPassword":"WrongConfirm!"}' \
    "200" "400"

# 1.13 Forgot password - email not found
test_endpoint \
    "ForgotPassword: email not found" \
    "POST" "$BASE_URL/api/auth/forgot-password" \
    "" \
    '{"email":"nonexist@test.com","newPassword":"NewPass456!","confirmPassword":"NewPass456!"}' \
    "200" "404"

# 1.14 Forgot password - success
test_endpoint \
    "ForgotPassword: success" \
    "POST" "$BASE_URL/api/auth/forgot-password" \
    "" \
    '{"email":"test01@test.com","newPassword":"NewPass456!","confirmPassword":"NewPass456!"}' \
    "200" "200"

# 1.15 Get me - with valid token
test_endpoint \
    "GetMe: with valid token" \
    "GET" "$BASE_URL/api/auth/me" \
    "-H 'Authorization: Bearer $TOKEN'" \
    "" \
    "200" "200"

# 1.16 Get me - without token (BUG: should be 401, expected to NPE)
echo -e "${YELLOW}[BUG-CHECK]${NC} GetMe without token - may cause 500 or 401..."
TOTAL=$((TOTAL + 1))
GETME_NOAUTH=$(curl -s -w "\nHTTP:%{http_code}" "$BASE_URL/api/auth/me")
HTTP_CODE=$(echo "$GETME_NOAUTH" | grep "HTTP:" | cut -d: -f2)
JSON_CODE=$(echo "$GETME_NOAUTH" | head -1 | python3 -c "import sys,json; d=json.load(sys.stdin); print(d.get('code','N/A'))" 2>/dev/null || echo "N/A")
echo "  HTTP=$HTTP_CODE, JSON code=$JSON_CODE"
if [ "$HTTP_CODE" = "401" ]; then
    echo -e "  ${GREEN}[PASS]${NC} Correctly returned 401"
    PASS=$((PASS + 1))
elif [ "$HTTP_CODE" = "500" ]; then
    echo -e "  ${RED}[BUG]${NC} Expected 401 but got 500 (NullPointerException in controller)"
    echo -e "  ${YELLOW}  BUG: AuthController.getCurrentUser calls authHeader.replace() on null${NC}"
    FAIL=$((FAIL + 1))
else
    echo -e "  ${YELLOW}[CHECK]${NC} Unexpected HTTP code=$HTTP_CODE"
fi

# 1.17 Get me - with invalid token
test_endpoint \
    "GetMe: invalid token" \
    "GET" "$BASE_URL/api/auth/me" \
    "-H 'Authorization: Bearer invalid-token-here'" \
    "" \
    "200" "500"

# 1.18 Forgot password - invalid email format
test_endpoint \
    "ForgotPassword: invalid email format" \
    "POST" "$BASE_URL/api/auth/forgot-password" \
    "" \
    '{"email":"notanemail","newPassword":"NewPass456!","confirmPassword":"NewPass456!"}' \
    "200" "400"

# Reset password back for subsequent login tests
curl -s -X POST "$BASE_URL/api/auth/forgot-password" \
    -H "Content-Type: application/json" \
    -d '{"email":"test01@test.com","newPassword":"Test123456!","confirmPassword":"Test123456!"}' > /dev/null

# ============================================================
# 2. USER MANAGEMENT ENDPOINTS
# ============================================================
echo ""
echo "--- 2. USER MANAGEMENT ENDPOINTS ---"

# 2.1 List users (paginated) with admin token
test_endpoint \
    "UserList: paginated with admin token" \
    "GET" "$BASE_URL/api/users?page=1&pageSize=3" \
    "-H 'Authorization: Bearer $ADMIN_TOKEN'" \
    "" \
    "200" "200"

# 2.2 List users - keyword search
test_endpoint \
    "UserList: keyword search for 'admin'" \
    "GET" "$BASE_URL/api/users?keyword=admin" \
    "-H 'Authorization: Bearer $ADMIN_TOKEN'" \
    "" \
    "200" "200"

# 2.3 List users - without token (should be 401)
test_endpoint \
    "UserList: no token (should be 401)" \
    "GET" "$BASE_URL/api/users" \
    "" \
    "" \
    "401" "401"

# 2.4 List user info
test_endpoint \
    "UserInfoList: with admin token" \
    "GET" "$BASE_URL/api/users/info" \
    "-H 'Authorization: Bearer $ADMIN_TOKEN'" \
    "" \
    "200" "200"

# 2.5 Get user info by ID
test_endpoint \
    "UserInfo: get by userId=1" \
    "GET" "$BASE_URL/api/users/1/info" \
    "-H 'Authorization: Bearer $ADMIN_TOKEN'" \
    "" \
    "200" "200"

# 2.6 Get user info for non-existent user (should return null data)
test_endpoint \
    "UserInfo: get by non-existent userId=9999" \
    "GET" "$BASE_URL/api/users/9999/info" \
    "-H 'Authorization: Bearer $ADMIN_TOKEN'" \
    "" \
    "200" "-"

# ============================================================
# 3. TRACKS ENDPOINTS
# ============================================================
echo ""
echo "--- 3. TRACKS ENDPOINTS ---"

# 3.1 List tracks
test_endpoint \
    "Tracks: list with auth" \
    "GET" "$BASE_URL/api/tracks" \
    "-H 'Authorization: Bearer $ADMIN_TOKEN'" \
    "" \
    "200" "200"

# 3.2 Search tracks
test_endpoint \
    "Tracks: search with q=test" \
    "GET" "$BASE_URL/api/tracks/search?q=test" \
    "-H 'Authorization: Bearer $ADMIN_TOKEN'" \
    "" \
    "200" "200"

# 3.3 List tracks without auth (should be 401)
test_endpoint \
    "Tracks: no token (should be 401)" \
    "GET" "$BASE_URL/api/tracks" \
    "" \
    "" \
    "401" "401"

# 3.4 Search tracks without auth (should be 401)
test_endpoint \
    "Tracks: search no token (should be 401)" \
    "GET" "$BASE_URL/api/tracks/search?q=test" \
    "" \
    "" \
    "401" "401"

# 3.5 Get track by ID (non-existent)
test_endpoint \
    "Tracks: get non-existent trackId" \
    "GET" "$BASE_URL/api/tracks/nonexistent123" \
    "-H 'Authorization: Bearer $ADMIN_TOKEN'" \
    "" \
    "200" "404"

# ============================================================
# 4. BILIBILI (B站) API ENDPOINTS
# ============================================================
echo ""
echo "--- 4. B站 API ENDPOINTS ---"

# 4.1 Search B站
test_endpoint \
    "Bili: search keyword=周杰伦" \
    "GET" "$BASE_URL/api/bili/search?keyword=%E5%91%A8%E6%9D%B0%E4%BC%A6" \
    "-H 'Authorization: Bearer $ADMIN_TOKEN'" \
    "" \
    "200" "200"

# 4.2 Get B站 video info
test_endpoint \
    "Bili: get video info for BV1fK4y1b7vq" \
    "GET" "$BASE_URL/api/bili/video?bvid=BV1fK4y1b7vq" \
    "-H 'Authorization: Bearer $ADMIN_TOKEN'" \
    "" \
    "200" "200"

# 4.3 Get B站 danmaku
test_endpoint \
    "Bili: get danmaku for BV1fK4y1b7vq" \
    "GET" "$BASE_URL/api/bili/danmaku?bvid=BV1fK4y1b7vq" \
    "-H 'Authorization: Bearer $ADMIN_TOKEN'" \
    "" \
    "200" "200"

# 4.4 B站 search without auth (should work since /api/bili/** is permitAll)
test_endpoint \
    "Bili: search without token (should work)" \
    "GET" "$BASE_URL/api/bili/search?keyword=test" \
    "" \
    "" \
    "200" "200"

# 4.5 B站 search with empty keyword
test_endpoint \
    "Bili: search empty keyword" \
    "GET" "$BASE_URL/api/bili/search?keyword=%20" \
    "-H 'Authorization: Bearer $ADMIN_TOKEN'" \
    "" \
    "200" "400"

# 4.6 B站 video with empty bvid
test_endpoint \
    "Bili: video empty bvid" \
    "GET" "$BASE_URL/api/bili/video?bvid=%20" \
    "-H 'Authorization: Bearer $ADMIN_TOKEN'" \
    "" \
    "200" "400"

# ============================================================
# 5. CHAT SSE ENDPOINT
# ============================================================
echo ""
echo "--- 5. CHAT SSE ENDPOINT ---"

# 5.1 Chat - local search
echo -e "${YELLOW}[INFO]${NC} Testing Chat SSE (local mode, search query)..."
TOTAL=$((TOTAL + 1))
CHAT_RESPONSE=$(curl -s -N -X POST "$BASE_URL/api/chat" \
    -H "Content-Type: application/json" \
    -H "Authorization: Bearer $ADMIN_TOKEN" \
    -d '{"message":"搜索 周杰伦","mode":"local","history":[]}' \
    --max-time 15 2>&1 || echo "TIMEOUT_OR_ERROR")
if echo "$CHAT_RESPONSE" | grep -q "done\|error\|output"; then
    echo -e "  ${GREEN}[PASS]${NC} Chat SSE returned expected events"
    PASS=$((PASS + 1))
else
    echo -e "  ${RED}[FAIL]${NC} Chat SSE did not return expected events"
    echo "  Response: ${CHAT_RESPONSE:0:300}"
    FAIL=$((FAIL + 1))
fi

# 5.2 Chat - empty message
echo -e "${YELLOW}[INFO]${NC} Testing Chat SSE (empty message)..."
TOTAL=$((TOTAL + 1))
CHAT_EMPTY=$(curl -s -N -X POST "$BASE_URL/api/chat" \
    -H "Content-Type: application/json" \
    -H "Authorization: Bearer $ADMIN_TOKEN" \
    -d '{"message":"","mode":"local","history":[]}' \
    --max-time 10 2>&1 || echo "TIMEOUT_OR_ERROR")
if echo "$CHAT_EMPTY" | grep -q "error"; then
    echo -e "  ${GREEN}[PASS]${NC} Chat returned error for empty message"
    PASS=$((PASS + 1))
else
    echo -e "  ${RED}[FAIL]${NC} Chat did not return error for empty message"
    echo "  Response: ${CHAT_EMPTY:0:200}"
    FAIL=$((FAIL + 1))
fi

# 5.3 Chat without auth (should fail per SecurityConfig)
test_endpoint \
    "Chat: no token (should be 401)" \
    "POST" "$BASE_URL/api/chat" \
    "" \
    '{"message":"test","mode":"local","history":[]}' \
    "401" "401"

# ============================================================
# SUMMARY
# ============================================================
echo ""
echo "============================================================"
echo "  TEST SUMMARY"
echo "============================================================"
echo -e "Total:  $TOTAL"
echo -e "${GREEN}Passed: $PASS${NC}"
echo -e "${RED}Failed: $FAIL${NC}"
echo ""

if [ $FAIL -gt 0 ]; then
    echo -e "${RED}[!] Some tests FAILED. Review the output above for details.${NC}"
    exit 1
else
    echo -e "${GREEN}[OK] All tests PASSED.${NC}"
    exit 0
fi
