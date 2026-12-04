#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
把爬虫产出（books.json / chapters.json）转成可执行的 SQL 脚本。

产出：sql/bookbar_data.sql
特性：
  * 前置 DELETE，可重复执行（验收 D3/D4：重跑不产生重复主键）
  * 显式指定主键 id，便于前端链接稳定、章节 book_id 可确定
  * 字符串统一用单引号 + 转义（\\ 与 ' ），不依赖 MySQL 特有转义
  * 分批 INSERT，避免单条 SQL 过长

仅用标准库。
"""
import json
import os

BASE_DIR = os.path.dirname(os.path.abspath(__file__))
OUT_DIR = os.path.join(BASE_DIR, "output")
SQL_DIR = os.path.join(BASE_DIR, "..", "sql")

PATH_BOOKS = os.path.join(OUT_DIR, "books.json")
PATH_CHAPTERS = os.path.join(OUT_DIR, "chapters.json")
PATH_SQL = os.path.abspath(os.path.join(SQL_DIR, "bookbar_data.sql"))

# 分类名 → book_category.id（与 bookbar_init.sql 的插入顺序一致）
CATEGORY_ID = {
    "白话短篇": 1,
    "古典长篇": 2,
    "志怪": 3,
    "武侠": 4,
    "演义": 5,
    "神魔": 6,
    "谴责": 7,
    "笔记": 8,
    "科幻": 9,
    "史部": 10,
    "诗集": 11,
    "别集": 12,
    "游记": 13,
}

# 标签：作者名 → book_tag.id（与 bookbar_init.sql 的 10 个标签一致）
TAG_ID = {
    "鲁迅": 1, "老舍": 2, "郁达夫": 3, "章回体": 4, "民国": 5,
    "白话": 6, "短篇": 7, "长篇": 8, "讽刺": 9, "启蒙": 10,
}


def sql_str(s):
    """字符串转义：反斜杠与单引号。"""
    if s is None:
        return "NULL"
    s = str(s).replace("\\", "\\\\").replace("'", "''")
    # 去掉可能破坏语句的控制字符
    s = s.replace("\x00", "")
    return "'" + s + "'"


def main():
    if not os.path.exists(PATH_BOOKS):
        raise SystemExit("缺少 %s，请先跑 --stage books" % PATH_BOOKS)

    books = json.load(open(PATH_BOOKS, encoding="utf-8"))
    chapters_store = {}
    if os.path.exists(PATH_CHAPTERS):
        chapters_store = json.load(open(PATH_CHAPTERS, encoding="utf-8"))

    lines = []
    w = lines.append

    w("-- =====================================================================")
    w("-- 书吧 · 轻量级在线阅读平台 —— 书籍与章节数据")
    w("-- 文件：sql/bookbar_data.sql")
    w("-- 由 spider/make_sql.py 从 spider/output/{books,chapters}.json 生成，请勿手改")
    w("--")
    w("-- 数据来源：中文维基文库 https://zh.wikisource.org")
    w("--   仅采集公有领域作品（页面自带 Public domain 声明，作者逝世逾 50 年）")
    w("--   遵守 1 请求/秒限速与可识别 User-Agent")
    w("--")
    w("-- 可重复执行：前置 DELETE 清空业务表，再按固定主键插入。")
    w("-- 执行方式（与 bookbar_init.sql 相同）：")
    w("--   Get-Content sql\\bookbar_data.sql -Raw -Encoding utf8 |")
    w("--     & \"D:\\Project\\mysql\\mysql-8.4.13-winx64\\bin\\mysql.exe\" -uroot -p      # 交互输入口令，勿写入脚本")
    w("--       --default-character-set=utf8mb4")
    w("-- =====================================================================")
    w("")
    w("USE bookbar;")
    w("SET NAMES utf8mb4;")
    w("SET FOREIGN_KEY_CHECKS = 0;")
    w("")
    w("-- 清空业务数据（顺序：先子表后父表；FK 已关闭，顺序只影响可读性）")
    w("DELETE FROM book_tag_rel;")
    w("DELETE FROM book_comment;")
    w("DELETE FROM bookshelf;")
    w("DELETE FROM reading_progress;")
    w("DELETE FROM book_chapter;")
    w("DELETE FROM book;")
    w("")
    w("-- 重置自增（让 id 从 1 开始，与脚本显式指定保持一致）")
    w("ALTER TABLE book AUTO_INCREMENT = 1;")
    w("ALTER TABLE book_chapter AUTO_INCREMENT = 1;")
    w("")
    w("SET FOREIGN_KEY_CHECKS = 1;")
    w("")

    # ---------------- 书籍 ----------------
    w("-- ---------------------------------------------------------------------")
    w("-- book：%d 本" % len(books))
    w("-- ---------------------------------------------------------------------")
    w("INSERT INTO book (id, title, title_simple, author, cover_url, intro,")
    w("                  word_count, chapter_count, status, heat, category_id,")
    w("                  source_url, create_time) VALUES")

    rows = []
    for b in books:
        cat_id = CATEGORY_ID.get(b["category"], 1)
        # 3 本有完整正文的书：连载中=1；其余无正文的仅展示元数据，标为完结=2
        has_ft = b.get("has_fulltext")
        status = 1 if has_ft else 2
        # 热度给个稳定的伪随机值（按序号，答辩时「热门」栏目有数据）
        heat = (b["seq"] * 137) % 9000 + 500
        chapter_count = 0
        if has_ft and b["title"] in chapters_store:
            chapter_count = len(chapters_store[b["title"]]["chapters"])
        elif not has_ft:
            chapter_count = 0    # 没有采正文的书，章节数记 0（不谎报）

        rows.append(
            "(%d, %s, %s, %s, NULL, %s, %d, %d, %d, %d, %d, %s, NOW())" % (
                b["seq"],
                sql_str(b["title"]),
                sql_str(b["title_simple"]),
                sql_str(b["author"]),
                sql_str(b["intro"]),
                int(b["word_count"]),
                chapter_count,
                status,
                heat,
                cat_id,
                sql_str(b["source_url"]),
            )
        )
    w(",\n".join(rows) + ";")
    w("")

    # ---------------- 章节 ----------------
    total_ch = 0
    cid = 1          # 全局章节 id：三本书共用，不能每本从 1 重来（否则主键冲突）
    # 遍历所有已采正文的书（不再硬编码三本），顺序与 books.json 一致
    ft_books = [b["title"] for b in books if b.get("has_fulltext")
                and b["title"] in chapters_store]
    print("  正文书 %d 本" % len(ft_books))
    for book_name in ft_books:
        # 找到这本书在 books 里的序号 = book.id
        book_id = None
        for b in books:
            if b["title"] == book_name:
                book_id = b["seq"]
                break
        if book_id is None:
            continue

        chs = chapters_store[book_name]["chapters"]
        total_ch += len(chs)
        w("-- ---------------------------------------------------------------------")
        w("-- book_chapter：%s 共 %d 章" % (book_name, len(chs)))
        w("-- ---------------------------------------------------------------------")
        # 分批 INSERT。每批都必须带完整的 INSERT 头，
        # 否则第二批会变成裸元组列表 → ERROR 1064 语法错误（实测踩过）
        BATCH = 10
        for i in range(0, len(chs), BATCH):
            w("INSERT INTO book_chapter (id, book_id, volume, chapter_no, title,")
            w("                          content, word_count) VALUES")
            part = []
            for c in chs[i:i + BATCH]:
                part.append("(%d, %d, %s, %d, %s, %s, %d)" % (
                    cid,
                    book_id,
                    sql_str(c.get("volume") or ""),
                    int(c["chapter_no"]),
                    sql_str(c["title"]),
                    sql_str(c["content"]),
                    int(c["word_count"]),
                ))
                cid += 1
            w(",\n".join(part) + ";")
            w("")

    # ---------------- 标签关联 ----------------
    w("-- ---------------------------------------------------------------------")
    w("-- book_tag_rel：按作者/体裁打标签（鲁迅→鲁迅、老舍→老舍，章回体长篇→章回体）")
    w("-- ---------------------------------------------------------------------")
    w("INSERT INTO book_tag_rel (book_id, tag_id) VALUES")
    rel = []
    for b in books:
        author = b["author"]
        cat = b["category"]
        tags = set()
        if author == "鲁迅":
            tags.update([TAG_ID["鲁迅"], TAG_ID["白话"], TAG_ID["短篇"], TAG_ID["启蒙"]])
        if author == "老舍":
            tags.update([TAG_ID["老舍"], TAG_ID["白话"], TAG_ID["讽刺"]])
        if author == "郁达夫":
            tags.update([TAG_ID["郁达夫"], TAG_ID["白话"], TAG_ID["民国"]])
        if cat in ("古典长篇", "演义", "神魔", "武侠"):
            tags.update([TAG_ID["章回体"], TAG_ID["长篇"]])
        if cat in ("白话短篇",):
            tags.update([TAG_ID["短篇"], TAG_ID["民国"]])
        if cat == "志怪":
            tags.update([TAG_ID["短篇"], TAG_ID["启蒙"]])
        if cat == "笔记":
            tags.update([TAG_ID["短篇"]])
        for tid in sorted(tags):
            rel.append("(%d, %d)" % (b["seq"], tid))
    w(",\n".join(rel) + ";")
    w("")

    w("-- =====================================================================")
    w("-- 校验")
    w("-- =====================================================================")
    w("SELECT '--- 数据装载结果 ---' AS info;")
    w("SELECT COUNT(*) AS book_count FROM book;")
    w("SELECT COUNT(*) AS chapter_count FROM book_chapter;")
    w("SELECT COUNT(*) AS tag_rel_count FROM book_tag_rel;")
    w("SELECT b.id, b.title, b.author, b.chapter_count,")
    w("       (SELECT COUNT(*) FROM book_chapter c WHERE c.book_id = b.id) AS actual_chapters")
    w("  FROM book b WHERE b.id IN (1, 2, 3) ORDER BY b.id;")

    text = "\n".join(lines)
    os.makedirs(SQL_DIR, exist_ok=True)
    with open(PATH_SQL, "w", encoding="utf-8") as f:
        f.write(text)

    size_mb = os.path.getsize(PATH_SQL) / 1024.0 / 1024.0
    print("已生成 %s" % PATH_SQL)
    print("  书籍 %d 本，章节 %d 章，标签关联 %d 条" % (len(books), total_ch, len(rel)))
    print("  文件大小 %.2f MB" % size_mb)


if __name__ == "__main__":
    main()
