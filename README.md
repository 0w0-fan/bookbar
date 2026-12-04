# 书吧 · 轻量级在线阅读平台

Java 企业级应用开发 课程期末项目（**C 挑战档**）——Spring Boot 的轻量级在线阅读平台。

提供书籍检索、在线阅读、书架收藏、阅读进度同步与书评互动；后台提供书籍 / 章节 / 用户 / 分类 / 标签 / 书评管理。

---

## 1. 环境版本

| 组件 | 版本 | 说明 |
|---|---|---|
| JDK | **Temurin 21.0.12.1**（编译目标 1.8） | 运行时 JDK 21，字节码兼容 8 |
| Spring Boot | **2.7.6** | 课程指定版本 |
| Maven | 3.10.0 | 构建工具 |
| MySQL | **8.4.13** | 字符集 utf8mb4 |
| MyBatis | mybatis-spring-boot-starter 2.2.2 | 持久层（XML 动态 SQL） |
| Druid | 1.2.20 | 连接池 |
| PageHelper | 1.4.7 | 分页 |
| Thymeleaf | Spring Boot 内置 3.0.x | 视图层 |
| Spring Security | 5.7.5 | 认证授权（SecurityFilterChain 写法） |
| Python | 3.15.0 | 爬虫（仅标准库） |

---

## 2. 依赖清单

| 依赖 | 版本 | 许可 |
|---|---|---|
| spring-boot-starter-web / thymeleaf / security | 2.7.6 | Apache-2.0 |
| mybatis-spring-boot-starter | 2.2.2 | Apache-2.0 |
| mysql-connector-j | 8.0.33 | GPL-2.0 with FOSS exception |
| druid-spring-boot-starter | 1.2.20 | Apache-2.0 |
| pagehelper-spring-boot-starter | 1.4.7 | MIT |
| lombok | 1.18.36 | MIT |
| thymeleaf-extras-springsecurity5 | 3.0.4.RELEASE | Apache-2.0 |

`lombok` 从 1.18.24 升到 **1.18.36**：1.18.24 在 JDK 21 下编译报
`NoSuchFieldError: JCTree$JCImport ... qualid`，1.18.36 起才支持 JDK 21。

---

## 3. 运行命令

### 3.1 准备数据库

```powershell
# 建库 + 9 张表 + 种子数据（管理员/VIP/普通用户、9 分类、10 标签）
Get-Content sql\bookbar_init.sql -Raw -Encoding utf8 |
  & "D:\Project\mysql\mysql-8.4.13-winx64\bin\mysql.exe" -uroot -p --default-character-set=utf8mb4

# 书籍与章节数据（50 本 + 258 章）
Get-Content sql\bookbar_data.sql -Raw -Encoding utf8 |
  & "D:\Project\mysql\mysql-8.4.13-winx64\bin\mysql.exe" -uroot -p --default-character-set=utf8mb4
```

> 执行 SQL 只能用上面这种**管道写法**；`source` 与 `cmd /c "<"` 在本机实测都会失败。

### 3.2 配置数据库口令（不进 Git）

```powershell
copy src\main\resources\application-local.yml.example src\main\resources\application-local.yml
# 编辑 application-local.yml，把 password 改成真实口令
```

`application-local.yml` 已被 `.gitignore` 排除。也可以用环境变量 `DB_PASSWORD` 覆盖。

### 3.3 打包与启动

```powershell
mvn clean package
java -jar target\bookbar-1.0.0.jar
# 访问 http://localhost:8081
```

### 3.4 多环境 Profile

| Profile | 用途 | 差异 |
|---|---|---|
| `local`（默认） | 本机开发 | 口令来自 application-local.yml |
| `dev` | 开发调试 | debug 日志、Thymeleaf 关缓存、打印 SQL |
| `prod` | 生产 | info 日志、Thymeleaf 开缓存、不打印 SQL、连 `bookbar_prod` |

```powershell
java -jar target\bookbar-1.0.0.jar --spring.profiles.active=dev
java -jar target\bookbar-1.0.0.jar --spring.profiles.active=prod
```

---

## 4. 演示账号

| 账号 | 口令 | 角色 |
|---|---|---|
| `admin` | `admin123` | ADMIN（后台全部权限） |
| `vip` | `vip123` | VIP（可读全部章节） |
| `user` | `user123` | USER（可读每本书前 3 章） |

口令在数据库中为 **BCrypt（cost=10）** 哈希，60 字符，不存明文。

---

## 5. 目录结构

```
bookbar/
├── pom.xml
├── sql/
│   ├── bookbar_init.sql      建库 + 9 张表 + 种子数据
│   └── bookbar_data.sql      50 本书 / 258 章（由爬虫生成）
├── spider/
│   ├── wikisource_spider.py  维基文库采集（仅标准库，1 请求/秒）
│   ├── make_sql.py           JSON → SQL
│   └── README.md             采集约束与踩坑记录
└── src/main/
    ├── java/com/bookbar/
    │   ├── controller/  service/  mapper/  pojo/  config/  common/
    └── resources/
        ├── application.yml / -dev.yml / -prod.yml / -local.yml(.example)
        ├── mapper/*.xml
        ├── templates/
        └── static/
```

---

## 6. 数据来源与合规

- 数据源：**中文维基文库**（https://zh.wikisource.org），**仅公有领域作品**（作者逝世逾 50 年）。
- 遵守 robot policy：走代理、**1 请求/秒**、并发 1、可识别 User-Agent。
- 不采集任何真实个人信息；用户表仅存用户名、密码哈希、可选邮箱。
- 密码 BCrypt 加密存储；日志与页面不输出敏感字段。

---

## 7. Git 提交规范

提交信息采用 `type(scope): 描述` 形式，例如：

```
feat(book): 实现多条件分页查询
fix(security): 修正未登录访问后台的重定向
docs: 补充部署说明
```
