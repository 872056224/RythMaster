CREATE DATABASE IF NOT EXISTS rhythm_master
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_unicode_ci;

USE rhythm_master;

-- ============================================================
-- 表1: tb_user (登录用户表) - 实验三要求
-- ============================================================
CREATE TABLE IF NOT EXISTS tb_user (
    id          BIGINT          AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    username    VARCHAR(50)     NOT NULL COMMENT '用户名',
    password    VARCHAR(255)    NOT NULL COMMENT '密码 (BCrypt加密)',
    email       VARCHAR(100)    NOT NULL COMMENT '邮箱',
    birthday    DATE            NULL     COMMENT '出生日期',
    avatar      VARCHAR(255)    NULL     COMMENT '头像URL',
    role        VARCHAR(20)     NOT NULL DEFAULT 'user' COMMENT '角色: user/admin',
    status      TINYINT         NOT NULL DEFAULT 1 COMMENT '状态: 1-启用, 0-禁用',
    created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',

    CONSTRAINT uk_tb_user_username UNIQUE KEY (username),
    CONSTRAINT uk_tb_user_email    UNIQUE KEY (email),
    INDEX idx_tb_user_created_at   (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='登录用户表';

-- ============================================================
-- 表2: tb_user_info (一般用户信息表) - 实验三要求
-- ============================================================
CREATE TABLE IF NOT EXISTS tb_user_info (
    id          BIGINT          AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    user_id     BIGINT          NOT NULL COMMENT '关联tb_user.id',
    name        VARCHAR(50)     NOT NULL COMMENT '姓名',
    age         INT             NULL     COMMENT '年龄',
    gender      VARCHAR(10)     NULL     COMMENT '性别: male/female/other',
    phone       VARCHAR(20)     NULL     COMMENT '手机号',
    address     VARCHAR(200)    NULL     COMMENT '地址',
    status      VARCHAR(20)     NOT NULL DEFAULT 'active' COMMENT '状态: active/inactive/banned',
    description TEXT            NULL     COMMENT '描述/备注',
    created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',

    CONSTRAINT fk_tb_user_info_user_id
        FOREIGN KEY (user_id) REFERENCES tb_user(id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    INDEX idx_tb_user_info_user_id   (user_id),
    INDEX idx_tb_user_info_status    (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='一般用户信息表';

-- ============================================================
-- 表3: tb_track (曲目信息表) - 项目扩展
-- ============================================================
CREATE TABLE IF NOT EXISTS tb_track (
    id          BIGINT          AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    track_id    VARCHAR(100)    NOT NULL COMMENT '曲目唯一标识 (subDir/filename)',
    title       VARCHAR(500)    NOT NULL COMMENT '曲目标题',
    author      VARCHAR(200)    NULL     COMMENT '作者/歌手',
    date_str    VARCHAR(20)     NULL     COMMENT '日期字符串 (YYYY-MM-DD)',
    filename    VARCHAR(500)    NULL     COMMENT '文件名',
    sub_dir     VARCHAR(100)    NULL     COMMENT '子目录',
    size        BIGINT          NULL     COMMENT '文件大小 (bytes)',
    bvid        VARCHAR(50)     NULL     COMMENT 'B站BV号',
    url         VARCHAR(500)    NULL     COMMENT '流媒体URL路径',
    duration    DOUBLE          NULL     COMMENT '时长 (秒)',
    created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',

    CONSTRAINT uk_tb_track_track_id UNIQUE KEY (track_id),
    INDEX idx_tb_track_title        (title(100)),
    INDEX idx_tb_track_author       (author(100)),
    INDEX idx_tb_track_bvid         (bvid),
    INDEX idx_tb_track_sub_dir      (sub_dir),
    FULLTEXT INDEX ft_tb_track_search (title, author, filename)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='曲目信息表';

-- ============================================================
-- 种子数据
-- ============================================================
-- 密码均为: Test123456! (BCrypt $2a$10$ rounds)
INSERT INTO tb_user (username, password, email, birthday, role, status) VALUES
('admin',     '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'admin@rhythmmaster.com',  '1990-01-01', 'admin', 1),
('zhangsan',  '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'zhangsan@example.com',    '1995-06-15', 'user',  1),
('lisi',      '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'lisi@example.com',        '1998-03-22', 'user',  1),
('wangwu',    '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'wangwu@example.com',      '2000-11-08', 'user',  1),
('zhaoliu',   '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'zhaoliu@example.com',     '1997-09-30', 'user',  1),
('sunqi',     '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'sunqi@example.com',       '1993-12-25', 'user',  1),
('zhouba',    '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'zhouba@example.com',      '1992-04-18', 'user',  1),
('wujiu',     '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'wujiu@example.com',       '1999-07-14', 'user',  0),
('zhengshi',  '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'zhengshi@example.com',    '1996-01-05', 'user',  1),
('testuser',  '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'test@example.com',        '2001-08-20', 'user',  1);

INSERT INTO tb_user_info (user_id, name, age, gender, phone, address, status, description) VALUES
(1,  '系统管理员', 30, 'male',   '13800000001', '北京市海淀区中关村1号',   'active', '系统管理员账号'),
(2,  '张三',       28, 'male',   '13800000002', '上海市浦东新区张江路2号', 'active', '普通用户'),
(3,  '李四',       26, 'female', '13800000003', '广州市天河区体育西路3号', 'active', '普通用户'),
(4,  '王五',       24, 'male',   '13800000004', '深圳市南山区科技园4号',   'active', '普通用户'),
(5,  '赵六',       27, 'female', '13800000005', '杭州市西湖区文三路5号',   'active', '普通用户'),
(6,  '孙七',       31, 'male',   '13800000006', '成都市武侯区天府大道6号', 'active', '普通用户'),
(7,  '周八',       32, 'male',   '13800000007', '武汉市洪山区珞喻路7号',   'active', '普通用户'),
(8,  '吴九',       23, 'female', '13800000008', '南京市鼓楼区汉口路8号',   'inactive', '账号已停用'),
(9,  '郑十',       29, 'male',   '13800000009', '西安市雁塔区长安路9号',   'active', '普通用户'),
(10, '测试用户',   22, 'other',  '13800000010', '天津市和平区南京路10号',  'active', '测试账号');
