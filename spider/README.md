# 书吧 · 数据采集爬虫

从**中文维基文库**（https://zh.wikisource.org）采集书籍元数据与正文。

---

## 1. 合规约束（硬性）

| 项 | 值 | 说明 |
|---|---|---|
| 数据源 | 中文维基文库 | 维基媒体基金会项目 |
| 作品范围 | **仅公有领域** | 页面自带 `Public domain` / `PD-old` 声明，作者逝世逾 50 年 |
| 代理 | `http://127.0.0.1:7897` | 直连返回 **429**（要求遵守 robot policy） |
| 请求频率 | **1 请求 / 秒**，并发 = 1 | `_throttle()` 全局强制 |
| User-Agent | `XueShuBaCourseProject/1.0 (student coursework; contact: 2024080910287@example.edu)` | 可识别 |

**不采集**：wenku8（站脚明示禁止采集）、古登堡（实测 503）。

---

## 2. 依赖

**仅 Python 标准库**：`urllib.request` / `json` / `re` / `time` / `os` / `sys` / `argparse`。

不需要 `pip install` 任何东西。实测环境：Python 3.15.0（Windows 11）。

---

## 3. 用法

```bash
cd D:\Project\IDEA\bookbar\spider

# 分阶段跑（可断点续传）
python wikisource_spider.py --stage meta      # 1. 采集候选书元数据
python wikisource_spider.py --stage books     # 2. 筛选出 50 本
python wikisource_spider.py --stage chapters  # 3. 采集 3 本书完整正文

# 或一次跑完
python wikisource_spider.py --all

# 生成 SQL
python make_sql.py
```

产出：

```
spider/output/
├── candidates_meta.json   候选池元数据（117 本，断点续传用）
├── books.json             最终 50 本元数据
├── chapters.json          3 本书的完整章节正文
└── spider.log             运行日志

sql/bookbar_data.sql       可直接执行的 SQL（约 4.5 MB）
```

`spider/output/` 已在 `.gitignore` 中排除，不提交仓库。

---

## 4. 实测耗时与请求数

| 阶段 | 请求数 | 耗时 |
|---|---|---|
| meta（117 本候选） | ~400 | 6.7 分钟 |
| chapters（3 本书 258 章） | ~310 | 约 12 分钟 |

按 1 请求/秒的理论下限是 710 秒（≈11.8 分钟），实测吻合，说明限速确实生效。

---

## 5. 关键技术决策（都来自实测踩坑，不是凭经验猜的）

### 5.1 章节枚举：`list=allpages&apprefix=` 而非 `prop=sections`

`action=parse&prop=sections` 对《紅樓夢》只返回 **1 条**（"校閱參考"），完全拿不到回目。
必须用 `list=allpages&apprefix=書名/`，实测《紅樓夢》返回 120 条、《三國演義》127 条。

### 5.2 短篇集（如《吶喊》）没有子页面

`allpages` 对《吶喊》返回 0 条——它是一级页面，故事各自独立成页。
回退方案：解析目录页 `<div class="ws-summary">` 里的 `#目錄` 链接列表，得到 14 篇。

### 5.3 正文边界

`<div class="mw-parser-output">` 是起点，`class="licenseContainer"` 是终点（**是 class 不是 id**）。
中间的 `id="headerContainer"` 是导航+作者表，必须整体剔除，否则正文里会混入"← 明天 一件小事 作者：魯迅"。
用 `<div>` 深度配对（`find_div_end`）切块，不用正则猜边界。

### 5.4 全角/半角不一致

《吶喊》目录里写的是「阿Ｑ正傳」（全角 U+FF31），真实页面是「阿Q正傳」（半角 Q）。
直接抓只得 7 个汉字，会被误判成"内容过短"跳过。
`fetch_page_robust()` 在失败时自动做全角→半角归一化重试。

### 5.5 繁简转换

`action=parse&variant=zh-cn`、`converttitles=1`、REST `html/zh-cn` **均不转换标题**（实测），
只能自建码表。

做法：
- `T2S_PAIRS` 是「繁简」成对字符串，构建时校验 token 长度与冲突；
- `to_simple()` 转换后若仍残留 `TRAD_RESIDUE` 里的已知繁体字，**抛异常**，绝不静默入库；
- `stage_books` 在写文件前做一次**全量体检**，把所有缺口一次报全，避免"修一个字崩一次"。

**只转换书名与作者**。简介和正文保留繁体原文（任务文档 8.4：正文不作转换）——
半简半繁的混排比纯繁体更糟。

### 5.6 数据质量过滤（`stage_books`）

候选 117 本里有 6 本不能要，判据都是实测出来的：

| 类型 | 判据 | 实例 |
|---|---|---|
| 空页面 | 正文 0 字且无子页 | 侠义佳人 |
| 重定向页 | 简介以「重定向到：」开头 | 水滸全傳 → 水滸傳 |
| 消歧义页 | 简介**开头 25 字内**出现「的版本包括/可以指/同名作品」 | 水滸傳、金瓶梅 |
| 子页空壳 | 子页 ≥5 且每页均字 < 200 | 金瓶梅（101 页仅 1480 字） |
| 残页 | 总字数 < 300 | 繡像義妖傳（55 字） |

**消歧义判定的坑**：《紅樓夢》的简介里也有"其他版本，參見紅樓夢 (消歧義)"，
但它有 120 回子页，是正文书。所以标记必须出现在**开头**，或该书没有成规模子页，才算消歧义页。

### 5.7 统计口径

- `book.chapter_count` = **真正入库的章节数**。未采正文的 47 本记 0，
  避免前端"说有 101 章但点进去是空的"。
- 上游真实篇目数另存 `upstream_sections`（仅在 books.json 里，供文档说明）。
- `book.word_count` 对 3 本正文书取 chapters.json 的实际合计；其余取上游估算。

---

## 6. 可重复执行

- `candidates_meta.json` 有 `body_hanzi` 的条目会跳过（断点续传）；
- `chapters.json` 已有章节会跳过；
- `bookbar_data.sql` 前置 `DELETE` + `ALTER TABLE ... AUTO_INCREMENT = 1`，
  重复执行不会产生重复主键（实测连跑两次，结果恒为 50 书 / 258 章 / 108 标签关联）。

---

## 7. 已知限制

1. **只有 3 本书有完整正文**（紅樓夢 120 章、三國演義 124 章、吶喊 14 篇）。
   其余 47 本只有元数据。这是任务规格（"50 本元数据 + 3 本完整正文"），不是缺陷。
2. `word_count` 对非正文书是按 wikitext 字节数 / 3 估算的近似值。
3. 正文保留繁体，页面需标注「原文为繁体，未作转换」。
4. 代理不可用时脚本会重试 5 次后放弃该页，不会无限挂住。
