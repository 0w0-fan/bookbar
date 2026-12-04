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
# 建库 + 9 张表 + 种子数据（管理员/VIP/普通用户、13 分类、10 标签）
Get-Content sql\bookbar_init.sql -Raw -Encoding utf8 |
  & "D:\Project\mysql\mysql-8.4.13-winx64\bin\mysql.exe" -uroot -p --default-character-set=utf8mb4

# 书籍与章节数据（165 本 + 403 章）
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

## 5. 安全设计

| 项 | 做法 |
|---|---|
| 密码存储 | BCrypt（cost=10），60 字符哈希，自带随机盐，单向不可逆；数据库无明文 |
| 角色模型 | RBAC 三类：`ADMIN` / `VIP` / `USER`；角色继承 `ADMIN ⊃ VIP ⊃ USER` |
| 角色前缀 | 库里存裸值 `ADMIN`，`UserDetailsService` 拼成 `ROLE_ADMIN`（`hasRole()` 会自动补前缀） |
| 配置写法 | `SecurityFilterChain` Bean（Spring Security 5.7 起 `WebSecurityConfigurerAdapter` 已废弃） |
| CSRF | **开启**。表单用 Thymeleaf `th:action` 自动注入隐藏域；无 token 的 POST 返回 403 |
| 未登录拦截 | 受保护路径 302 → `/login`，登录后回原页面 |
| 越权拦截 | 已登录但角色不足返回 403（`user`、`vip` 访问 `/admin/**` 均被拦） |
| 账号禁用 | `sys_user.status=0` 时登录被拒 |
| 敏感信息 | 日志只记用户名与角色，不记口令/哈希；邮箱在页面展示时脱敏 |
| 参数安全 | 全 SQL 参数化（`#{}`），无字符串拼接 |

### 权限矩阵

| 功能 | 访客 | USER | VIP | ADMIN |
|---|:--:|:--:|:--:|:--:|
| 浏览首页 / 列表 / 搜索 | ✅ | ✅ | ✅ | ✅ |
| 书籍详情 / 章节目录 | ✅ | ✅ | ✅ | ✅ |
| 阅读正文（前 3 章） | ✅ | ✅ | ✅ | ✅ |
| 阅读正文（全部章节） | ❌ | ❌ | ✅ | ✅ |
| 书架 / 阅读进度 / 发书评 | ❌ | ✅ | ✅ | ✅ |
| 后台管理（书籍/章节/用户/分类/标签/书评） | ❌ | ❌ | ❌ | ✅ |

---

## 6. 前台功能（阶段 4）

| 页面 | 路径 | 说明 |
|---|---|---|
| 首页 | `/` | 推荐 / 最新 / 热门三栏，每栏 8 本；分类快捷入口 |
| 书库 | `/books` | 分页 12 本/页；关键词、分类、标签、作者**四条件自由组合** |
| 搜索 | `/search` | 等价 `/books?keyword=`，保留独立入口 |
| 详情 | `/books/{id}` | 简介、标签、目录（前 12 章）、书评、加入书架、继续阅读 |
| 目录 | `/books/{id}/chapters` | 全部章节；无权章节标 `VIP` |
| 阅读器 | `/books/{id}/read/{chapterId}` | 上/下一章、字号缩放、三种背景色、进度自动保存 |
| 书架 | `/bookshelf` | 我的收藏 |

**关键实现**

- **多条件分页**：MyBatis `<where>` + `<if>` 动态 SQL，四条件任意组合；
  分页由 PageHelper 完成，翻页链接显式带上全部条件，**翻页后条件不丢失**。
- **越界页码**：`pageNum<=0` 归一到第 1 页；超出总页数归到末页（PageHelper `reasonable=true`）。
- **章节权限**：VIP/ADMIN 读全部，USER 与访客只读前 3 章。判断在 **Service 层**，
  被锁章节的正文**不会进入模板**（不是用 CSS 藏起来）。
- **书架幂等**：`INSERT IGNORE` + 联合唯一键，重复点击不报错也不产生第二行。
- **进度 upsert**：`INSERT ... ON DUPLICATE KEY UPDATE`，一条 SQL 完成有则更新无则插入。
- **CSRF**：所有 `POST/DELETE` 接口要求 `_csrf`，页面通过 `<meta name="_csrf">` 提供，
  `book.js` / `reader.js` 读取后放进请求头。

---

## 7. 后台管理（阶段 5）

| 模块 | 路径 | 功能 |
|---|---|---|
| 书籍 | `/admin/books` | 列表（关键词/分类/状态三条件 + 分页）、新增、编辑、删除 |
| 章节 | `/admin/books/{id}/chapters` | 按书查看、新增、编辑、删除 |
| 用户 | `/admin/users` | 列表、改角色与状态、删除 |
| 分类 | `/admin/categories` | 行内增删改 |
| 标签 | `/admin/tags` | 行内增删改 |
| 书评 | `/admin/comments` | 列表、搜索、删除 |

**三个要点**

- **删除二次确认**：所有删除共用一个表单片段，统一带
  `onsubmit="return confirm('确认删除？此操作不可撤销。')"`。
  文案写死不拼变量——Thymeleaf 3 禁止把字符串变量输出到事件属性，否则直接抛
  `Only variable expressions returning numbers or booleans are allowed in this context`。
- **编辑回显**：新增与编辑共用 `admin/book-form.html`，
  靠 `mode` 切换提交地址与 `_method`；编辑时表单各字段由后端实体回填。
- **RESTful 方法**：HTML 表单只能发 GET/POST，
  通过 `spring.mvc.hiddenmethod.filter.enabled=true` + 隐藏域 `_method`
  转换成 PUT / DELETE，URL 保持 REST 风格。

**后台自身的安全约束**

- 整类挂在 `/admin/**` 下，由 `SecurityConfig` 的 `hasRole("ADMIN")` 统一拦截，
  方法内不重复判权（判权只写一处，避免遗漏）。
- 管理员**不能改自己的角色/状态、不能删除自己**，否则一次误操作就会把自己锁在后台外。
- 用户列表**不查 password 字段**，邮箱按 `ab***@域名` 脱敏展示。
- 删除书籍时，章节 / 书架 / 阅读进度 / 书评 / 标签关联五张表由外键
  `ON DELETE CASCADE` 级联清理，不需要在 Service 里手写五条 DELETE。

---

## 8. 异步与定时任务（阶段 6 · C 档要求项）

**线程池**（`AsyncConfig`）

| 参数 | 值 | 说明 |
|---|---|---|
| 核心 / 最大线程 | 4 / 8 | 固定上限，不会无限起线程 |
| 队列容量 | 100 | 超出的任务进入队列 |
| 拒绝策略 | `CallerRunsPolicy` | 队列满时由调用线程执行，任务不丢 |
| 线程名前缀 | `bookbar-async-` | 日志里可与 `nio-8081-exec-*` 区分 |
| 关闭行为 | 等待在途任务 30s | 避免统计算到一半被打断 |

**任务清单**

| 任务 | 触发 | 频率 | 做什么 |
|---|---|---|---|
| 重算热度 | `@Scheduled` + 手动 `@Async` | 每 10 分钟 | 热度 = 收藏×5 + 书评×3 + 阅读人数×1 |
| 校准章节统计 | `@Scheduled` + 手动 `@Async` | 每天 03:30 | 按实际章节回写 `chapter_count` / `word_count` |

**关键实现说明**

- **`@Async` 方法必须放在独立 Bean**（`AsyncTaskRunner`）。
  写在调用方同一个类里，内部 `this.xxx()` 调用会绕过 Spring 代理，
  注解**完全不生效**、退化成同步执行——代码看着「用了 @Async」，页面照样卡住。
- **状态与执行分离**：`TaskRegistry` 持有运行标记与日志队列（内存，最多 50 条），
  `AsyncTaskRunner` 只负责跑。两边共享同一份状态，后台页面查的就是它。
- **防重复提交**：`AtomicBoolean` 做 CAS 占用，连点按钮不会把同一任务重复塞进线程池。
- **定时任务不再套 `@Async`**：调度线程本身已独立，再套一层只会让「跑没跑」更难追踪。
- 任务日志**不落库**：属于运行时观测数据，写表会污染 9 张表的结构，重启即清空。

**验证方式**（答辩可现场演示）

1. 后台「任务管理」点「立即执行」→ 页面**立刻**跳回，不转圈；
2. 记录表出现 RUNNING → SUCCESS，带耗时；
3. `jcmd <pid> Thread.print` 可见 `bookbar-async-1..4` 与 `scheduling-1` 线程。

---

## 9. H5 移动端适配

| 断点 | 覆盖 |
|---|---|
| ≤1200px | 书卡 3 列 |
| ≤900px | 书卡 2 列、详情页竖排、章节单列 |
| ≤640px | 手机布局（见下） |

**手机端要点**

- 导航折叠为汉堡菜单，展开为整行下拉，条目高度 ≥44px（触摸目标）。
- 书卡改为「封面左 + 信息右」横排，一屏能看更多。
- 阅读器：纸张铺满、行距 2.0、工具栏吸顶、翻章按钮整行大按钮。
- **左右滑动翻章**：`touchstart`/`touchend` 取横坐标差，三个条件同时满足才触发
  （横向位移 >60px、横向明显大于纵向、触摸时长 <800ms），避免竖滑翻页时误触。
- 后台表格在手机上改为**卡片式**：`thead` 隐藏，每个 `td` 用 `data-label` 显示字段名。
- 输入框 `font-size: 16px`：低于 16px 时 iOS Safari 聚焦会自动放大页面。
- 刘海屏用 `env(safe-area-inset-*)` 留安全区。

---

## 10. 目录结构

```
bookbar/
├── pom.xml
├── sql/
│   ├── bookbar_init.sql      建库 + 9 张表 + 种子数据
│   └── bookbar_data.sql      165 本书 / 403 章（由爬虫生成）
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

## 11. 数据来源与合规

- 数据源：**中文维基文库**（https://zh.wikisource.org），**仅公有领域作品**（作者逝世逾 50 年）。
- 遵守 robot policy：走代理、**1 请求/秒**、并发 1、可识别 User-Agent。
- 不采集任何真实个人信息；用户表仅存用户名、密码哈希、可选邮箱。
- 密码 BCrypt 加密存储；日志与页面不输出敏感字段。

---

## 12. Git 提交规范

提交信息采用 `type(scope): 描述` 形式，例如：

```
feat(book): 实现多条件分页查询
fix(security): 修正未登录访问后台的重定向
docs: 补充部署说明
```
