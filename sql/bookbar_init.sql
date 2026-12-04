-- =====================================================================
-- 书吧 · 轻量级在线阅读平台 —— 建库建表与种子数据
-- 文件：sql/bookbar_init.sql
-- 数据库：bookbar    字符集：utf8mb4 / utf8mb4_general_ci
-- 表数：9 张
--
-- 执行方式（任务文档 5 阶段 1 实测唯一可用写法，source 与 cmd "<" 都会失败）：
--   Get-Content sql\bookbar_init.sql -Raw -Encoding utf8 |
--     & "D:\Project\mysql\mysql-8.4.13-winx64\bin\mysql.exe" -uroot -p      # 交互输入口令，勿写入脚本 --default-character-set=utf8mb4
--
-- 可重复执行：先 DROP 再 CREATE，不残留旧结构。
-- =====================================================================

DROP DATABASE IF EXISTS bookbar;
CREATE DATABASE bookbar DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE bookbar;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ---------------------------------------------------------------------
-- 1. sys_user 用户表
--    password 存 BCrypt 60 字符哈希；role 存 ADMIN / VIP / USER（不带 ROLE_ 前缀，
--    前缀由 UserDetailsService 拼装，见任务文档 8.2 注意事项）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS sys_user;
CREATE TABLE sys_user (
    id          INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    username    VARCHAR(50)  NOT NULL                COMMENT '登录名，唯一',
    password    VARCHAR(100) NOT NULL                COMMENT 'BCrypt 哈希，60 字符',
    nickname    VARCHAR(50)  NOT NULL DEFAULT ''     COMMENT '昵称',
    email       VARCHAR(100)          DEFAULT NULL   COMMENT '邮箱（页面脱敏展示）',
    role        VARCHAR(20)  NOT NULL DEFAULT 'USER' COMMENT '角色：ADMIN / VIP / USER',
    status      TINYINT      NOT NULL DEFAULT 1      COMMENT '状态：0 禁用 / 1 正常',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '注册时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username),
    KEY idx_role (role),
    KEY idx_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '用户表';

-- ---------------------------------------------------------------------
-- 2. book_category 书籍分类
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS book_category;
CREATE TABLE book_category (
    id         INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    name       VARCHAR(50)  NOT NULL                COMMENT '分类名，唯一',
    sort_order INT          NOT NULL DEFAULT 0      COMMENT '排序值，越小越前',
    PRIMARY KEY (id),
    UNIQUE KEY uk_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '书籍分类表';

-- ---------------------------------------------------------------------
-- 3. book 书籍
--    title 存繁体原文；title_simple 存简体，搜索时两者都匹配（任务文档 8.4）
--    status：0 下架/草稿（前台不可见） / 1 连载 / 2 完结
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS book;
CREATE TABLE book (
    id            INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    title         VARCHAR(200) NOT NULL                COMMENT '书名（繁体原文）',
    title_simple  VARCHAR(200) NOT NULL                COMMENT '书名（简体，用于搜索展示）',
    author        VARCHAR(100) NOT NULL DEFAULT ''     COMMENT '作者（简体）',
    cover_url     VARCHAR(500)          DEFAULT NULL   COMMENT '封面地址；空则前端 CSS 占位',
    intro         TEXT                                 COMMENT '简介',
    word_count    INT          NOT NULL DEFAULT 0      COMMENT '总字数',
    chapter_count INT          NOT NULL DEFAULT 0      COMMENT '章节数（冗余统计）',
    status        TINYINT      NOT NULL DEFAULT 1      COMMENT '0 下架/草稿，1 连载，2 完结',
    heat          INT          NOT NULL DEFAULT 0      COMMENT '热度（阅读次数）',
    category_id   INT UNSIGNED          DEFAULT NULL   COMMENT '分类 id',
    source_url    VARCHAR(500)          DEFAULT NULL   COMMENT '数据来源链接',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_category (category_id),
    KEY idx_status (status),
    KEY idx_heat (heat),
    KEY idx_create_time (create_time),
    KEY idx_title_simple (title_simple),
    CONSTRAINT fk_book_category FOREIGN KEY (category_id)
        REFERENCES book_category (id) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '书籍表';

-- ---------------------------------------------------------------------
-- 4. book_chapter 章节
--    content 为 LONGTEXT；目录页查询禁止带 content（任务文档 8.9）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS book_chapter;
CREATE TABLE book_chapter (
    id         INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    book_id    INT UNSIGNED NOT NULL                COMMENT '所属书籍 id',
    volume     VARCHAR(100) NOT NULL DEFAULT ''     COMMENT '卷名，无卷为空串',
    chapter_no INT          NOT NULL DEFAULT 1      COMMENT '章节序号，从 1 开始',
    title      VARCHAR(200) NOT NULL                COMMENT '章节标题',
    content    LONGTEXT                             COMMENT '正文（繁体原文）',
    word_count INT          NOT NULL DEFAULT 0      COMMENT '本章字数',
    PRIMARY KEY (id),
    KEY idx_book_no (book_id, chapter_no),
    CONSTRAINT fk_chapter_book FOREIGN KEY (book_id)
        REFERENCES book (id) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '章节表';

-- ---------------------------------------------------------------------
-- 5. book_tag 标签
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS book_tag;
CREATE TABLE book_tag (
    id   INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    name VARCHAR(50)  NOT NULL                COMMENT '标签名，唯一',
    PRIMARY KEY (id),
    UNIQUE KEY uk_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '标签表';

-- ---------------------------------------------------------------------
-- 6. book_tag_rel 书籍-标签关联
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS book_tag_rel;
CREATE TABLE book_tag_rel (
    id      INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    book_id INT UNSIGNED NOT NULL                COMMENT '书籍 id',
    tag_id  INT UNSIGNED NOT NULL                COMMENT '标签 id',
    PRIMARY KEY (id),
    UNIQUE KEY uk_book_tag (book_id, tag_id),
    KEY idx_tag (tag_id),
    CONSTRAINT fk_rel_book FOREIGN KEY (book_id)
        REFERENCES book (id) ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_rel_tag FOREIGN KEY (tag_id)
        REFERENCES book_tag (id) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '书籍标签关联表';

-- ---------------------------------------------------------------------
-- 7. bookshelf 书架收藏
--    联合唯一 (user_id, book_id) 保证「重复加书架幂等」（验收 A11）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS bookshelf;
CREATE TABLE bookshelf (
    id          INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     INT UNSIGNED NOT NULL                COMMENT '用户 id',
    book_id     INT UNSIGNED NOT NULL                COMMENT '书籍 id',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '加入时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_book (user_id, book_id),
    KEY idx_book (book_id),
    CONSTRAINT fk_shelf_user FOREIGN KEY (user_id)
        REFERENCES sys_user (id) ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_shelf_book FOREIGN KEY (book_id)
        REFERENCES book (id) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '书架收藏表';

-- ---------------------------------------------------------------------
-- 8. reading_progress 阅读进度
--    联合唯一 (user_id, book_id) 支撑 INSERT ... ON DUPLICATE KEY UPDATE（验收 A12）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS reading_progress;
CREATE TABLE reading_progress (
    id          INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     INT UNSIGNED NOT NULL                COMMENT '用户 id',
    book_id     INT UNSIGNED NOT NULL                COMMENT '书籍 id',
    chapter_id  INT UNSIGNED          DEFAULT NULL   COMMENT '最后阅读章节 id',
    percent     DECIMAL(5, 2) NOT NULL DEFAULT 0.00  COMMENT '阅读百分比 0-100',
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_book (user_id, book_id),
    KEY idx_chapter (chapter_id),
    CONSTRAINT fk_progress_user FOREIGN KEY (user_id)
        REFERENCES sys_user (id) ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_progress_book FOREIGN KEY (book_id)
        REFERENCES book (id) ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_progress_chapter FOREIGN KEY (chapter_id)
        REFERENCES book_chapter (id) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '阅读进度表';

-- ---------------------------------------------------------------------
-- 9. book_comment 书评
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS book_comment;
CREATE TABLE book_comment (
    id          INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     INT UNSIGNED NOT NULL                COMMENT '评论人 id',
    book_id     INT UNSIGNED NOT NULL                COMMENT '书籍 id',
    content     VARCHAR(1000) NOT NULL               COMMENT '书评内容',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发表时间',
    PRIMARY KEY (id),
    KEY idx_book_time (book_id, create_time),
    KEY idx_user (user_id),
    CONSTRAINT fk_comment_user FOREIGN KEY (user_id)
        REFERENCES sys_user (id) ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_comment_book FOREIGN KEY (book_id)
        REFERENCES book (id) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '书评表';

SET FOREIGN_KEY_CHECKS = 1;

-- =====================================================================
-- 种子数据
-- =====================================================================

-- 三个演示账号：密码均为 BCrypt(cost=10) 真实哈希，已用 BCryptPasswordEncoder.matches() 验证
--   admin / admin123  → ADMIN
--   vip   / vip123    → VIP
--   user  / user123   → USER
INSERT INTO sys_user (username, password, nickname, email, role, status) VALUES
('admin', '$2a$10$AUqeyEkusr/Hu2DL/Uahv.O9nUp1INnUQwcXttOdz.nliNjPoP4ta', '管理员',   'admin@bookbar.edu',   'ADMIN', 1),
('vip',   '$2a$10$EqPYU8zlTfb/Y8Knhx0R1uGrWtDKOoVjUoG5MT3FDE2bkEHELaVR2', '资深书友', 'vip@bookbar.edu',     'VIP',   1),
('user',  '$2a$10$HJ/9Uy92y3ymtEXRbkK8AOSw.ZvjyT9aLVhbA7s2Iyf3nRBCHlP7W', '普通读者', 'reader@bookbar.edu',  'USER',  1);

-- 9 个分类
INSERT INTO book_category (name, sort_order) VALUES
('白话短篇', 1),
('古典长篇', 2),
('志怪',     3),
('武侠',     4),
('演义',     5),
('神魔',     6),
('谴责',     7),
('笔记',     8),
('科幻',     9),
('史部',    10),
('诗集',    11),
('别集',    12),
('游记',    13);

-- 10 个标签
INSERT INTO book_tag (name) VALUES
('鲁迅'), ('老舍'), ('郁达夫'), ('章回体'), ('民国'),
('白话'), ('短篇'), ('长篇'), ('讽刺'), ('启蒙');

-- =====================================================================
-- 校验（执行后可直接观察）
-- =====================================================================
SELECT '--- 表清单 ---' AS info;
SHOW TABLES;
SELECT COUNT(*) AS table_count FROM information_schema.tables
 WHERE table_schema = 'bookbar' AND table_type = 'BASE TABLE';

SELECT '--- 种子数据 ---' AS info;
SELECT id, username, role, status, LENGTH(password) AS pwd_len FROM sys_user ORDER BY id;
SELECT COUNT(*) AS category_count FROM book_category;
SELECT COUNT(*) AS tag_count FROM book_tag;
