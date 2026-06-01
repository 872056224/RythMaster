# Rhythm Master — 综合技术文档

## 项目概述

Rhythm Master 是 AuraPlayer (Next.js/React) → Vue 3 + SpringBoot 3.x 的完整复刻项目。

**AuraPlayer 核心分析：**
- 复古未来主义终端 (Retro-Futuristic Terminal) 视觉风格
- 深色背景 (#131314) + 薄荷绿主色调 (#6feee1)
- 点阵背景 + CRT 扫描线/辉光效果
- 双模式：本地曲库搜索 / B站云端搜索
- AI Agent 对话交互（SSE 流式）
- 弹幕叠加层、时钟面板、状态栏

**技术栈映射：**

| AuraPlayer (原) | Rhythm Master (新) |
|---|---|
| Next.js 16 (App Router) | Vue 3 + Vite + Vue Router |
| React 19 + TypeScript | Vue 3 Composition API + JavaScript |
| Tailwind CSS 4 | 自定义 CSS + Element Plus 主题覆盖 |
| @anthropic-ai/claude-agent-sdk | 后端 API + 可选AI集成 |
| Next.js API Routes | SpringBoot 3.x REST Controllers |
| Context API (4 providers) | Pinia Stores |
| 文件系统扫描 | MyBatis + MySQL + 文件系统 |
| SSE (Server-Sent Events) | Spring SSE / WebFlux |
| 无内置认证 | JWT Token 认证 |

---

## 一、前端架构 (Vue 3 + Element Plus)

### 1.1 技术栈
- Vue 3.4+ (Composition API + `<script setup>`)
- Vite 5
- Vue Router 4
- Pinia (状态管理)
- Element Plus (UI组件库)
- Axios (HTTP client)
- Google Fonts: Space Grotesk, Inter, Press Start 2P, VT323
- Material Symbols (图标)

### 1.2 目录结构
```
frontend/
├── src/
│   ├── api/                    # API 请求封装
│   │   ├── auth.js             # 登录/注册/忘记密码
│   │   ├── user.js             # 用户管理 CRUD
│   │   ├── track.js            # 曲库相关
│   │   ├── search.js           # 搜索
│   │   └── chat.js             # AI 对话 (SSE)
│   ├── assets/
│   │   └── images/
│   ├── components/
│   │   ├── atoms/              # 原子组件
│   │   │   ├── GlowDot.vue     # 发光指示点
│   │   │   ├── BlockCursor.vue # 块状光标
│   │   │   ├── SpectrumBars.vue# 频谱动画条
│   │   │   ├── ProgressBar.vue # 终端风格进度条
│   │   │   └── Badge.vue       # 标签
│   │   ├── molecules/          # 分子组件
│   │   │   ├── ControlBar.vue  # 播放控制栏
│   │   │   ├── SeekBar.vue     # 进度拖动条
│   │   │   ├── VolumeControl.vue# 音量控制
│   │   │   ├── TrackInfo.vue   # 当前曲目信息
│   │   │   └── CommandInput.vue# 终端命令输入
│   │   └── organisms/          # 有机体组件
│   │       ├── Player.vue      # 播放器主体
│   │       ├── Playlist.vue    # 播放列表
│   │       ├── ClockPanel.vue  # 时钟面板
│   │       ├── AgentChat.vue   # AI 对话界面
│   │       └── StatusBar.vue   # 底部状态栏
│   ├── composables/            # Hooks (组合式函数)
│   │   ├── useAudioPlayer.js   # 音频播放
│   │   ├── useClock.js         # 实时时钟
│   │   ├── useSSE.js           # SSE 流式通信
│   │   └── useTheme.js         # 主题切换
│   ├── layouts/
│   │   ├── DefaultLayout.vue   # 默认布局（含Header+StatusBar）
│   │   └── AuthLayout.vue      # 认证页面布局
│   ├── router/
│   │   └── index.js            # 路由配置
│   ├── stores/                 # Pinia 状态管理
│   │   ├── auth.js             # 认证状态
│   │   ├── player.js           # 播放器状态
│   │   ├── mode.js             # 模式切换
│   │   ├── theme.js            # 主题/风格
│   │   └── chat.js             # AI 对话状态
│   ├── styles/
│   │   ├── variables.css       # CSS 设计令牌
│   │   ├── global.css          # 全局样式 + 终端特效
│   │   ├── element-override.css# Element Plus 主题覆盖
│   │   ├── theme-blue.css      # 蓝色主题
│   │   └── theme-yellow.css    # 黄色主题
│   ├── views/
│   │   ├── LoginView.vue       # 登录页
│   │   ├── RegisterView.vue    # 注册页
│   │   ├── ForgotPasswordView.vue # 忘记密码页
│   │   ├── HomeView.vue        # 主页（播放器）
│   │   ├── UserManageView.vue  # 用户管理（列表）
│   │   └── InfoView.vue        # 信息页
│   ├── App.vue
│   └── main.js
├── index.html
├── package.json
├── vite.config.js
└── .env
```

### 1.3 路由设计
```
/login              → LoginView        (公开)
/register           → RegisterView     (公开)
/forgot-password    → ForgotPasswordView (公开)
/                   → HomeView         (需认证)
/info               → InfoView         (需认证)
/user-management    → UserManageView   (需认证)
```

### 1.4 页面要求对照

| 课程要求 | 实现位置 |
|---|---|
| 登录页 (响应式, 800px分界) | LoginView.vue |
| 注册页 (邮箱+生日验证) | RegisterView.vue |
| 忘记密码页 (新密码=确认密码) | ForgotPasswordView.vue |
| 主页 (响应式) | HomeView.vue |
| 切换背景 (蓝/黄) | 全局 ThemeStore + CSS 变量 |
| 用户列表 (el-table + 分页) | UserManageView.vue |

---

## 二、后端架构 (SpringBoot 3.x + MyBatis)

### 2.1 技术栈
- SpringBoot 3.2+
- MyBatis 3.0+ (SpringBoot Starter)
- MySQL 8.0
- JWT (jjwt 0.12+)
- Maven
- JDK 17+
- Spring Validation
- Spring Security (可选，JWT filter)

### 2.2 目录结构
```
backend/
├── src/main/java/com/rhythmmaster/
│   ├── RhythMasterApplication.java
│   ├── config/
│   │   ├── WebConfig.java          # CORS + 静态资源配置
│   │   ├── SecurityConfig.java     # Spring Security + JWT
│   │   └── MyBatisConfig.java      # MyBatis 配置
│   ├── controller/
│   │   ├── AuthController.java     # 登录/注册/忘记密码
│   │   ├── UserController.java     # 用户管理 CRUD
│   │   ├── TrackController.java    # 曲库扫描/搜索/流媒体
│   │   └── SearchController.java   # 搜索接口
│   ├── service/
│   │   ├── AuthService.java        # 认证业务
│   │   ├── UserService.java        # 用户管理
│   │   ├── TrackService.java       # 曲库服务
│   │   └── FileService.java        # 文件存储
│   ├── dao/
│   │   ├── UserDao.java            # 用户数据访问
│   │   └── TrackDao.java           # 曲目数据访问
│   ├── entity/
│   │   ├── User.java               # 用户实体
│   │   ├── Track.java              # 曲目实体
│   │   └── dto/                    # 数据传输对象
│   │       ├── LoginRequest.java
│   │       ├── RegisterRequest.java
│   │       ├── PasswordResetRequest.java
│   │       └── ApiResponse.java
│   ├── security/
│   │   ├── JwtTokenProvider.java   # JWT 生成/验证
│   │   ├── JwtAuthenticationFilter.java
│   │   └── UserDetailsServiceImpl.java
│   └── exception/
│       ├── GlobalExceptionHandler.java
│       └── BusinessException.java
├── src/main/resources/
│   ├── application.yml
│   ├── mapper/
│   │   ├── UserMapper.xml
│   │   └── TrackMapper.xml
│   └── db/
│       └── schema.sql              # 数据库初始化脚本
└── pom.xml
```

### 2.3 数据库设计 (MySQL)

#### 表1: `tb_user` (登录用户表)
```sql
CREATE TABLE tb_user (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    username    VARCHAR(50)  NOT NULL UNIQUE,
    password    VARCHAR(255) NOT NULL,
    email       VARCHAR(100) NOT NULL UNIQUE,
    birthday    DATE,
    avatar      VARCHAR(255),
    created_at  DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);
```

#### 表2: `tb_user_info` (一般用户信息表，用于列表展示)
```sql
CREATE TABLE tb_user_info (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT REFERENCES tb_user(id),
    name        VARCHAR(50)  NOT NULL,
    age         INT,
    gender      VARCHAR(10),
    phone       VARCHAR(20),
    address     VARCHAR(200),
    status      VARCHAR(20) DEFAULT 'active',
    description TEXT,
    created_at  DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);
```

#### 表3: `tb_track` (曲目信息表)
```sql
CREATE TABLE tb_track (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    track_id    VARCHAR(100) NOT NULL UNIQUE,
    title       VARCHAR(500) NOT NULL,
    author      VARCHAR(200),
    date_str    VARCHAR(20),
    filename    VARCHAR(500),
    sub_dir     VARCHAR(100),
    size        BIGINT,
    bvid        VARCHAR(50),
    url         VARCHAR(500),
    created_at  DATETIME DEFAULT CURRENT_TIMESTAMP
);
```

### 2.4 API 接口列表

#### 认证模块 `/api/auth`
| Method | Path | Description |
|---|---|---|
| POST | /api/auth/login | 用户登录 |
| POST | /api/auth/register | 用户注册 |
| POST | /api/auth/forgot-password | 忘记密码/修改密码 |
| GET | /api/auth/me | 获取当前用户信息 |

#### 用户管理 `/api/users`
| Method | Path | Description |
|---|---|---|
| GET | /api/users | 用户列表（分页） |
| POST | /api/users | 添加用户 |
| PUT | /api/users/{id} | 更新用户 |
| DELETE | /api/users/{id} | 删除用户 |

#### 曲库 `/api/tracks`
| Method | Path | Description |
|---|---|---|
| GET | /api/tracks | 获取曲库列表 |
| GET | /api/tracks/scan | 扫描本地曲库 |
| GET | /api/tracks/search?q= | 搜索曲目 |
| GET | /api/tracks/{id}/stream | 流媒体播放 |

---

## 三、视觉风格复刻要点

### AuraPlayer 关键视觉元素 → Vue/Element Plus 实现方案

1. **点阵背景** → `radial-gradient` 在 body 上
2. **CRT 辉光** → `box-shadow: inset 0 0 48px` + `text-shadow`
3. **扫描线** → `::after` 伪元素 + `repeating-linear-gradient` 动画
4. **薄荷绿主色** → 覆盖 Element Plus `--el-color-primary` 为 `#6feee1`
5. **Space Grotesk 字体** → Google Fonts 引入
6. **块状光标** → CSS animation `blink`
7. **频谱动画** → CSS bars animation
8. **终端风格进度条** → 2px 高度 + glow playhead
9. **On Air 指示器** → 红点 + pulse 动画 + glow
10. **玻璃态效果** → `backdrop-filter: blur(30px)` + 低透明度背景
11. **暗色滚动条** → webkit 自定义
12. **状态栏** → 固定在底部的终端信息栏
13. **代码装饰文字** → 低透明度、不可交互的装饰性终端文本

### 主题系统
- 默认：赛博朋克终端深色主题 (AuraPlayer 风格)
- 蓝色主题：`--el-color-primary: #409EFF` (课程要求)
- 黄色主题：`--el-color-primary: #E6A23C` (课程要求)

---

## 四、功能模块对照

| AuraPlayer 功能 | Rhythm Master 实现 |
|---|---|
| Logo 组件 | Logo.vue (SVG + 文字) |
| ModeSwitch (本地/云端) | ModeSwitch.vue + modeStore |
| ClockPanel | ClockPanel.vue + useClock composable |
| Player (播放器) | Player.vue + useAudioPlayer composable |
| Playlist | Playlist.vue (el-table 终端风格) |
| AgentChat (AI对话) | AgentChat.vue + useSSE composable |
| StatusBar | StatusBar.vue |
| DanmakuOverlay | DanmakuOverlay.vue (可选) |
| ControlBar (播放控制) | ControlBar.vue |
| SeekBar | SeekBar.vue |
| VolumeControl | VolumeControl.vue |
| CommandInput | CommandInput.vue |
| 本地搜索 API | TrackController + TrackService |
| 流媒体 API | TrackController.stream() |
| AI Chat SSE | 暂用模拟/简易后端替代 |

---

## 五、开发顺序

1. **Phase 1**: Leader 技术文档 ✅ (本文档)
2. **Phase 2**: Architect — 数据库schema + API详细设计 + 项目脚手架
3. **Phase 3**: Backend — SpringBoot 完整实现
4. **Phase 4**: Frontend — Vue 3 + Element Plus 完整实现
5. **Phase 5**: QA — 单元测试 + 集成测试
6. **Phase 6**: Reviewer — 代码审查 + 与 AuraPlayer 对比
