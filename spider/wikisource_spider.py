#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
书吧 · 轻量级在线阅读平台 —— 数据采集爬虫
=========================================

数据源：中文维基文库 https://zh.wikisource.org
       （仅采集公有领域作品：作者逝世逾 50 年 / 页面自带 PD 声明）

硬约束（任务文档 3.3 节）
--------------------------------
* 仅使用 Python 标准库（urllib / json / re / time / os / sys）
* 必须走代理 127.0.0.1:7897（直连返回 429）
* 请求频率硬上限 1 请求 / 秒，并发数 = 1
* User-Agent 可识别

产出（spider/output/，不提交 Git）
--------------------------------
* candidates_meta.json  候选书元数据（含作者/简介/字数）
* books.json            最终 50 本元数据
* chapters.json         3 本书的完整章节正文
* spider.log            运行日志

用法
----
    python wikisource_spider.py --stage meta       # 采集候选元数据（断点续传）
    python wikisource_spider.py --stage books      # 筛选出 50 本
    python wikisource_spider.py --stage chapters   # 采集 3 本书全部章节
    python wikisource_spider.py --all              # 全流程

可重复执行：每个阶段都会读已有 JSON 做断点续传，不会重复请求已完成的条目。
"""
from __future__ import print_function

import argparse
import json
import os
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

# =====================================================================
# 配置
# =====================================================================
PROXY = "http://127.0.0.1:7897"
USER_AGENT = ("XueShuBaCourseProject/1.0 "
              "(student coursework; contact: 2024080910287@example.edu)")
API = "https://zh.wikisource.org/w/api.php"
SITE = "https://zh.wikisource.org/wiki/"

BASE_DIR = os.path.dirname(os.path.abspath(__file__))
OUT_DIR = os.path.join(BASE_DIR, "output")
os.makedirs(OUT_DIR, exist_ok=True)

PATH_CANDIDATES = os.path.join(OUT_DIR, "candidates_meta.json")
PATH_BOOKS = os.path.join(OUT_DIR, "books.json")
PATH_CHAPTERS = os.path.join(OUT_DIR, "chapters.json")
PATH_LOG = os.path.join(OUT_DIR, "spider.log")

# 代理可用性交给 urllib 处理；若本机无代理则回退直连（仅调试用）
_handlers = [urllib.request.ProxyHandler({"http": PROXY, "https": PROXY})]
OPENER = urllib.request.build_opener(*_handlers)

# 3 本完整正文（任务文档 5 阶段 2 建议）
# 必须保留全文的经典长篇（体量大但阅读价值高，作为"整本书"演示）
FULLTEXT_BOOKS = ["紅樓夢", "三國演義", "吶喊"]


def compute_fulltext_books(cand=None):
    """
    正文采集清单：经典长篇 + 所有"短书"。

    只给短书抓正文的原因：长篇动辄七八十万字，几十本加起来会让
    data 脚本与数据库体积失控；而短书（≤3 万字）几十本合起来
    才三四十万字，既让读者点得开，又控制体积。
    """
    if cand is None:
        cand = load_json(PATH_CANDIDATES, {})

    picked = list(FULLTEXT_BOOKS)
    for t, v in cand.items():
        if v.get("missing"):
            continue
        if t in picked:
            continue
        # 章回体短篇用估字数，单页短篇用正文汉字数
        n = v.get("est_word_count") or v.get("body_hanzi") or 0
        if FULLTEXT_MIN_CHARS <= n <= FULLTEXT_MAX_CHARS:
            picked.append(t)
    return picked

# 候选分类 → 数据库分类名（对应 book_category 表 9 个分类）
CATEGORY_MAP = {
    "Category:白話短篇小說": "白话短篇",
    "Category:志怪小說": "志怪",
    "Category:武俠小說": "武侠",
    "Category:演義小說": "演义",
    "Category:神魔小说": "神魔",
    "Category:譴責小說": "谴责",
    "Category:筆記小說": "笔记",
    "Category:科幻小說": "科幻",
    # 以下为扩充书库新增的分类来源（2026-12-04 追加）
    "Category:章回小說": "古典长篇",
    "Category:史書": "史部",
    "Category:詩集": "诗集",
    "Category:別集": "别集",
    "Category:遊記": "游记",
}

# 分类里混有非书籍条目（会议纪要、单篇论文、碑刻拓片等），按标题特征剔除
JUNK_TITLE_PAT = re.compile(
    r"(研討會|研讨会|會議|会议|座談|座谈|演講|演讲|報告書|报告书|"
    r"學報|学报|期刊|雜誌|杂志|專利|专利|標準|标准|通知|公告)$"
)

# 正文自动选取的规模上限：只给"短书"抓全文，长篇只存书目，
# 避免整库正文体积失控（用户 2026-12-04 要求：正文适量、书目尽量多）
FULLTEXT_MAX_CHARS = 30000
FULLTEXT_MIN_CHARS = 1000

# 古典长篇：单独校验存在性后并入候选池
CLASSIC_LONG = ["紅樓夢", "三國演義", "水滸傳", "西遊記", "金瓶梅", "儒林外史",
                "三國志通俗演義", "水滸全傳", "鏡花緣", "老殘遊記"]

# =====================================================================
# 限速与请求
# =====================================================================
_last_request_at = 0.0
REQUEST_COUNT = 0
_log_fh = None


def log(msg):
    line = "[%s] %s" % (time.strftime("%H:%M:%S"), msg)
    print(line)
    if _log_fh:
        _log_fh.write(line + "\n")
        _log_fh.flush()


def _throttle():
    """严格 1 请求 / 秒（全局，不分接口）。"""
    global _last_request_at
    wait = 1.0 - (time.time() - _last_request_at)
    if wait > 0:
        time.sleep(wait)
    _last_request_at = time.time()


def api(params, retries=5):
    """调用 MediaWiki API，带限速、重试与退避。"""
    global REQUEST_COUNT
    p = dict(params)
    p.setdefault("format", "json")
    p.setdefault("formatversion", "2")
    url = API + "?" + urllib.parse.urlencode(p)

    last_err = None
    for attempt in range(1, retries + 1):
        _throttle()
        REQUEST_COUNT += 1
        try:
            req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
            with OPENER.open(req, timeout=60) as resp:
                return json.loads(resp.read().decode("utf-8"))
        except urllib.error.HTTPError as e:
            last_err = "HTTP %s" % e.code
            # 429：要求遵守 robot policy，退避更久（任务文档 8.5）
            time.sleep((2.0 if e.code == 429 else 1.5) * attempt)
        except Exception as e:
            last_err = "%s: %s" % (type(e).__name__, e)
            time.sleep(1.5 * attempt)
    log("    [请求失败] %s" % last_err)
    return None


# =====================================================================
# HTML 解析工具（纯标准库）
# =====================================================================
_DIV_TAG = re.compile(r"<(/?)div\b", re.I)

_ENTITIES = [
    ("&nbsp;", " "), ("&lt;", "<"), ("&gt;", ">"), ("&amp;", "&"),
    ("&quot;", '"'), ("&#39;", "'"), ("&#91;", "["), ("&#93;", "]"),
    ("&#160;", " "), ("&#8203;", ""), ("&#95;", "_"), ("&#124;", "|"),
    ("&#124;", "|"), ("&#x27;", "'"),
]


def find_div_end(html, start):
    """从 '<div' 起按 <div>/</div> 深度配对，返回匹配的 </div> 之后偏移；失败 -1。"""
    if not html.startswith("<div", start):
        return -1
    depth = 0
    i = start
    n = len(html)
    while i < n:
        m = _DIV_TAG.search(html, i)
        if not m:
            return -1
        if m.group(1) == "/":
            depth -= 1
            if depth == 0:
                return html.find(">", m.start()) + 1
        else:
            depth += 1
        i = m.end()
    return -1


def cut_block(html, marker):
    """切掉包含 marker 的整个 div 块（不影响其余结构）。"""
    pos = html.find(marker)
    if pos < 0:
        return html
    s = html.rfind("<div", 0, pos)
    if s < 0:
        return html
    e = find_div_end(html, s)
    if e < 0:
        return html
    return html[:s] + html[e:]


def html_to_text(html):
    """HTML → 纯文本。保留换行（段落边界）、去掉引用角标与残留标签。"""
    t = re.sub(r"<script.*?</script>", " ", html, flags=re.S)
    t = re.sub(r"<style.*?</style>", " ", t, flags=re.S)
    # 脚注角标
    t = re.sub(r'<sup[^>]*class="reference[^"]*"[^>]*>.*?</sup>', "", t, flags=re.S)
    # 页面校验用的页码锚点
    t = re.sub(r'<span[^>]*class="pagenum[^"]*"[^>]*>.*?</span>', "", t, flags=re.S)
    # 段落 / 换行 → 真正的换行
    t = re.sub(r"</(p|div|li|tr|h[1-6])>", "\n", t, flags=re.I)
    t = re.sub(r"<br\s*/?>", "\n", t, flags=re.I)
    t = re.sub(r"<[^>]+>", "", t)
    for a, b in _ENTITIES:
        t = t.replace(a, b)
    t = re.sub(r"[ \t\u3000]+", " ", t)
    t = re.sub(r"\n\s*\n+", "\n", t)
    return t.strip()


BREAK = chr(10)   # 换行符常量，避免 heredoc 转义问题

# 章节页导航碎片（维基文库每回页首尾都有）
_NAV_FRAGMENTS = [
    r"回目录", r"回目錄", r"上一回", r"下一回", r"上一章", r"下一章",
    r"◀", r"▶", r"←", r"→",
    r"目錄", r"目录",
]
_NAV_LINE = re.compile(
    r"^(\s*(回目录|回目錄|上一回|下一回|上一章|下一章|◀|▶|←|→|目錄|目录|三國演義|紅樓夢|吶喊))+\s*$"
)


def strip_nav_noise(text, book_title=""):
    """
    清理章节正文的导航碎片。

    实测噪声形态（不清理会直接进数据库）：
      * 紅樓夢：开头「上一回 回目录 下一回」，结尾同样
      * 三國演義：开头「目錄 三國演義 ◀上一回」，结尾「◀上一回 下一回▶ 三國演義」
    处理策略：按行清理；整行都是导航的删除，行首行尾的导航词剥离。
    """
    out = []
    for line in text.split(BREAK):
        s = line.strip()
        if not s:
            continue
        # 整行是导航
        if _NAV_LINE.match(s):
            continue
        # 行首剥离
        s = re.sub(r"^(回目录|回目錄|上一回|下一回|上一章|下一章|◀|▶|←|→)\s*", "", s)
        if book_title and s.startswith(book_title):
            s = s[len(book_title):].strip()
        s = re.sub(r"^(回目录|回目錄|上一回|下一回|上一章|下一章|◀|▶|←|→)\s*", "", s)
        # 行尾剥离
        s = re.sub(r"\s*(回目录|回目錄|上一回|下一回|上一章|下一章|◀|▶|←|→)\s*$", "", s)
        if book_title and s.endswith(book_title):
            s = s[: -len(book_title)].strip()
        s = re.sub(r"\s*(◀\s*上一回|下一回\s*▶|◀|▶)\s*$", "", s)
        if s:
            out.append(s)
    return BREAK.join(out)


def count_hanzi(s):
    return len(re.findall(r"[\u4e00-\u9fff]", s))


# ---------------- 元数据抽取 ----------------

_INTRO_DROP = [
    r"^作者[：:]",
    r"^[←→]$",
    r"^\d{3,4}年",
    r"^發表於",
    r"^发表于",
    r"^本作品收錄於",
    r"^姊妹计划",
    r"^相关导览",
    r"^参阅维基百科",
    r"^閲文言維基大典",
    r"^版本信息$",
    r"^目錄$",
    r"^目录$",
    r"^此[朝明朝清]作品",
    r"^这部作品",
    r"^Public domain",
]


def _looks_like_toc(line):
    """目录行：多为「第一回 …」「卷一」等短标题串联，判据是分隔符密度高。"""
    return line.count(" | ") >= 3


def extract_author(html):
    """作者：优先取「作者：」后的链接文字，其次取 Author: 链接。"""
    m = re.search(r'作者[：:]\s*</span>\s*<a[^>]*>([^<]+)</a>', html)
    if m:
        return m.group(1).strip()
    m = re.search(r'title="Author:([^"]+)"', html)
    if m:
        return urllib.parse.unquote(m.group(1)).strip()
    return ""


def extract_intro(head_html, body_text):
    """
    简介：优先取 headerContainer 里的描述段落（维基文库的信息框正文），
    取不到则退回正文前 120 个汉字。
    """
    txt = html_to_text(head_html)
    keep = []
    for line in txt.split("\n"):
        line = line.strip()
        if not line:
            continue
        if any(re.match(p, line) for p in _INTRO_DROP):
            continue
        if _looks_like_toc(line):
            continue
        if len(line) < 6:
            continue
        keep.append(line)
    intro = re.sub(r"\s+", " ", " ".join(keep)).strip()
    # 行内残留的姊妹计划/导览尾巴（常直接接在简介后面，无换行）
    intro = re.split(r"姊妹计划|相关导览|参阅维基百科|閲文言維基大典|版本信息", intro)[0].strip()

    if count_hanzi(intro) < 20:
        # 回退：正文前 120 汉字
        plain = re.sub(r"\s+", "", body_text)
        intro = plain[:120]
    return intro[:300]


# ---------------- 页面获取 ----------------

def fetch_page(page):
    """
    拉取单个页面。
    返回 dict: {author, intro, body_text, body_hanzi, raw_len} 或 None
    """
    d = api({"action": "parse", "page": page, "prop": "text",
             "disablelimitreport": "1", "disableeditsection": "1"})
    if not d or "parse" not in d:
        return None
    html = d["parse"].get("text", "")
    if not html:
        return None

    author = extract_author(html)

    # ① 截掉页脚版权区
    cut = html.find('class="licenseContainer')
    if cut < 0:
        cut = html.find('class="licensetpl')
    if cut > 0:
        s = html.rfind("<div", 0, cut)
        if s > 0:
            html = html[:s]

    # ② 取出 headerContainer（简介来源）并整体剔除
    head_html = ""
    hp = html.find('id="headerContainer"')
    if hp >= 0:
        hs = html.rfind("<div", 0, hp)
        he = find_div_end(html, hs) if hs >= 0 else -1
        if hs >= 0 and he > 0:
            head_html = html[hs:he]
            html = html[:hs] + html[he:]

    body_text = html_to_text(html)
    return {
        "author": author,
        "intro": extract_intro(head_html, body_text),
        "body_text": body_text,
        "body_hanzi": count_hanzi(body_text),
        "raw_len": len(html),
    }


def _to_halfwidth_ascii(s):
    """全角 ASCII（！-～U+FF01-FF5E）→ 半角。用于修复「阿Ｑ正傳」这类标题。"""
    out = []
    for ch in s:
        o = ord(ch)
        if 0xFF01 <= o <= 0xFF5E:
            out.append(chr(o - 0xFEE0))
        elif o == 0x3000:
            out.append(" ")
        else:
            out.append(ch)
    return "".join(out)


def fetch_page_robust(page, min_hanzi=50):
    """
    抓取页面，失败或内容过短时按「全角→半角」再试一次。

    实测：《吶喊》目录里的「阿Ｑ正傳」用全角 Q，真实页面是「阿Q正傳」（半角 Q），
    直接抓只得到 7 个汉字，会被误判成「内容过短」而跳过。
    """
    info = fetch_page(page)
    if info is not None and info["body_hanzi"] >= min_hanzi:
        return info, page
    alt = _to_halfwidth_ascii(page)
    if alt != page:
        info2 = fetch_page(alt)
        if info2 is not None and info2["body_hanzi"] >= min_hanzi:
            return info2, alt
    return info, page


def enum_subpages(book):
    """allpages + apprefix 枚举子页面（古典小说只能靠这个，prop=sections 返回空）。"""
    out = []
    cont = {}
    while True:
        params = {"action": "query", "list": "allpages",
                  "apprefix": book + "/", "aplimit": "500"}
        params.update(cont)
        d = api(params)
        if not d:
            break
        for p in d.get("query", {}).get("allpages", []):
            out.append(p["title"])
        if "continue" in d:
            cont = d["continue"]
        else:
            break
    return out


def toc_links(page):
    """从目录页 <div class=ws-summary> 的 #目錄 列表里取章节链接（短篇集用）。"""
    d = api({"action": "parse", "page": page, "prop": "text",
             "disablelimitreport": "1", "disableeditsection": "1"})
    if not d or "parse" not in d:
        return []
    html = d["parse"].get("text", "")

    # 定位 ws-summary（目录区）
    s = html.find('class="ws-summary"')
    if s < 0:
        return []
    ds = html.rfind("<div", 0, s)
    de = find_div_end(html, ds) if ds >= 0 else -1
    seg = html[ds:de] if de > 0 else html[s:]

    out, seen = [], set()
    for m in re.finditer(r'href="/wiki/([^"#?]+)"', seg):
        t = urllib.parse.unquote(m.group(1)).replace("_", " ")
        if t.startswith(("File:", "Image:", "Category:", "Author:", "Special:",
                         "Help:", "Template:", "Wikisource:", "Page:", "Index:",
                         "Talk:", "User:", "Portal:")):
            continue
        if t in seen:
            continue
        seen.add(t)
        out.append(t)
    return out


def batch_sizes(titles):
    """批量取页面 wikitext 字节数（单次最多 50 个标题），用于估算字数。"""
    total = 0
    for i in range(0, len(titles), 50):
        chunk = titles[i:i + 50]
        d = api({"action": "query", "prop": "info", "titles": "|".join(chunk)})
        if not d:
            continue
        for p in d.get("query", {}).get("pages", []):
            total += int(p.get("length") or 0)
    return total


def source_url(title):
    return SITE + urllib.parse.quote(title.replace(" ", "_"))


# =====================================================================
# 阶段 1：候选元数据
# =====================================================================

def load_json(path, default):
    if os.path.exists(path):
        try:
            with open(path, encoding="utf-8") as f:
                return json.load(f)
        except Exception:
            pass
    return default


def save_json(path, data):
    tmp = path + ".tmp"
    with open(tmp, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
    os.replace(tmp, path)


def category_members(cat):
    out = []
    cont = {}
    while True:
        params = {"action": "query", "list": "categorymembers", "cmtitle": cat,
                  "cmlimit": "500", "cmnamespace": "0"}
        params.update(cont)
        d = api(params)
        if not d:
            break
        for m in d.get("query", {}).get("categorymembers", []):
            out.append(m["title"])
        if "continue" in d:
            cont = d["continue"]
        else:
            break
    return out


def stage_meta():
    log("=" * 60)
    log("阶段 meta：采集候选书元数据")
    log("=" * 60)

    cache = load_json(PATH_CANDIDATES, {})

    # ① 收集候选（分类 → 数据库分类）
    #    无论有无缓存都要重扫分类：新增分类来源时若直接吃缓存，
    #    新分类下的书永远进不来。扫分类只有十几个请求，代价可忽略。
    cand = dict(cache) if cache else {}
    if cache:
        log("从缓存恢复 %d 条候选（仍会重扫分类以纳入新增来源）" % len(cache))

    skipped = []
    for cat, label in CATEGORY_MAP.items():
        members = category_members(cat)
        kept = 0
        for t in members:
            # 剔除子页面（如「史記/卷001」）与非书籍条目（会议纪要、学报等）
            if "/" in t or JUNK_TITLE_PAT.search(t):
                skipped.append(t)
                continue
            cand.setdefault(t, {"categories": []})
            if label not in cand[t]["categories"]:
                cand[t]["categories"].append(label)
            kept += 1
        log("  %-28s → %-6s 收 %d / 原 %d" % (cat, label, kept, len(members)))
    if skipped:
        log("  已剔除子页面与非书条目 %d 个" % len(skipped))
    save_json(PATH_CANDIDATES, cand)

    # ①b 固定候补（不论是否走缓存都要补齐）
    #    CLASSIC_LONG：古典长篇不完全挂在分类下，需单独点名
    #    FULLTEXT_BOOKS：吶喊是短篇集，不属于任何候选分类；若不显式加入，
    #    会出现「chapters 抓了正文、books 里却没有这本书」的断裂
    before = len(cand)
    for t in CLASSIC_LONG:
        cand.setdefault(t, {"categories": []})
        if "古典长篇" not in cand[t]["categories"]:
            cand[t]["categories"].append("古典长篇")
    for t in FULLTEXT_BOOKS:
        cand.setdefault(t, {"categories": []})
        if not cand[t]["categories"]:
            cand[t]["categories"].append("白话短篇")
    if len(cand) != before:
        log("补齐固定候补 %d 本（总数 %d）" % (len(cand) - before, len(cand)))
    save_json(PATH_CANDIDATES, cand)

    # ② 逐本补齐元数据（已有 body_hanzi 的跳过 = 断点续传）
    todo = [t for t in cand if "body_hanzi" not in cand[t]]
    log("需要抓取元数据：%d 本（已有 %d 本）" % (len(todo), len(cand) - len(todo)))

    for idx, title in enumerate(todo, 1):
        info = fetch_page(title)
        if info is None:
            cand[title]["missing"] = True
            log("  [%3d/%d] %-16s 页面不存在或抓取失败" % (idx, len(todo), title))
            continue
        cand[title].update({
            "author": info["author"],
            "intro": info["intro"],
            "body_hanzi": info["body_hanzi"],
            "raw_len": info["raw_len"],
        })
        # 子页面数量（判断是章回体还是单页短篇）
        subs = enum_subpages(title)
        if subs:
            cand[title]["subpages"] = len(subs)
            cand[title]["subpage_sample"] = subs[:3]
            bytes_total = batch_sizes(subs)
            # UTF-8 中文约 3 字节/字 → 估算字数
            cand[title]["est_word_count"] = int(bytes_total / 3)
        else:
            cand[title]["subpages"] = 0
            cand[title]["est_word_count"] = info["body_hanzi"]

        log("  [%3d/%d] %-16s 作者=%-8s 汉字=%-6d 子页=%-3d 估字数=%d"
            % (idx, len(todo), title, cand[title]["author"] or "（无）",
               cand[title]["body_hanzi"], cand[title]["subpages"],
               cand[title]["est_word_count"]))

        if idx % 10 == 0:
            save_json(PATH_CANDIDATES, cand)

    save_json(PATH_CANDIDATES, cand)
    ok = [t for t in cand if not cand[t].get("missing")]
    with_author = [t for t in ok if cand[t].get("author")]
    log("")
    log("采集完成：候选 %d 本，可用 %d 本，有作者 %d 本" % (len(cand), len(ok), len(with_author)))
    log("累计请求 %d 次（约 %.1f 分钟）" % (REQUEST_COUNT, REQUEST_COUNT / 60.0))
    return cand


# =====================================================================
# 阶段 2：筛选 50 本
# =====================================================================
# 每个分类的目标数量，合计 50
QUOTA = {
    "古典长篇": 25,
    "白话短篇": 30,
    "志怪": 25,
    "武侠": 20,
    "演义": 10,
    "神魔": 25,
    "谴责": 18,
    "笔记": 15,
    "科幻": 8,
    "史部": 25,
    "诗集": 25,
    "别集": 8,
    "游记": 10,
}


# ---------------- 数据清洗 ----------------

_AUTHOR_JUNK = [
    r"（页面不存在）", r"\(页面不存在\)", r"（頁面不存在）",
    r"\s*\([^)]*\)\s*$", r"\s*（[^）]*）\s*$",
]
_AUTHOR_PLACEHOLDER = {"不題撰人", "不题撰人", "佚名", "無名氏", "无名氏", ""}


def clean_author(a):
    """清洗作者字段：去「（页面不存在）」「(清)」等后缀，占位名归为「佚名」。"""
    if not a:
        return "佚名"
    a = a.strip()
    for p in _AUTHOR_JUNK:
        a = re.sub(p, "", a)
    a = a.strip()
    if a in _AUTHOR_PLACEHOLDER:
        return "佚名"
    return a or "佚名"


_REDIRECT_PAT = re.compile(r"^(重定向到|重新導向到|Redirect(ed)? to)[：:]")


def is_redirect_page(intro, body):
    """重定向页：正文/简介以「重定向到：X」开头。"""
    head = re.sub(r"\s+", "", (intro or "")[:60] + (body or "")[:60])
    return bool(_REDIRECT_PAT.match(head))


_DISAMBIG_MARKERS = ("的版本包括", "可以指", "可能指", "消歧義", "消歧义",
                     "下列作品", "以下作品", "同名作品")


def is_disambiguation(intro, body, subpages=0):
    """
    消歧义页判定。

    关键：标记必须出现在简介**开头**，或该书没有成规模的子页。
    反例：紅樓夢的简介是「这是紅樓夢（数字化文本），120回……有關紅樓夢的
    其他版本，參見紅樓夢 (消歧義)」——"版本"出现在句中，且它有 120 回子页，
    显然是正文书而非消歧义页。若只按关键词匹配会误杀。
    """
    text = re.sub(r"\s+", "", (intro or "") + (body or "")[:200])
    if not text:
        return False
    head = text[:25]
    if any(m in head for m in _DISAMBIG_MARKERS):
        return True
    # 标记不在开头：只有当它没有成规模子页时，才认为是消歧义页
    if subpages < 5 and any(m in text for m in _DISAMBIG_MARKERS):
        return True
    return False


_TOC_LINE = re.compile(r"^(目錄|目录)?((第[一二三四五六七八九十百]+[卷回篇集])|(序|跋|附錄|附录|凡例|自序|自敘|作者小傳|作者自志))+$")


def is_toc_intro(intro):
    """简介是否为目录罗列（如「目錄第一卷第二卷…」或「第一回…第二回…」）。"""
    if not intro:
        return True
    compact = re.sub(r"\s+", "", intro)
    if _TOC_LINE.match(compact):
        return True
    # 「目錄」开头且「第X卷」出现 3 次以上
    if compact.startswith(("目錄", "目录")) and len(re.findall(r"第[一二三四五六七八九十百]+[卷回]", compact)) >= 3:
        return True
    # 任意位置的章回罗列：出现 4 次以上说明是目录而非简介
    if len(re.findall(r"第[一二三四五六七八九十百零]+[卷回]", compact)) >= 4:
        return True
    # 维基文库的「未完成」提示，本身不是简介
    if compact.startswith(("此文档未完成", "此文檔未完成", "此页面", "此頁面")):
        return True
    return False


def stage_books(cand=None):
    log("")
    log("=" * 60)
    log("阶段 books：筛选 50 本元数据")
    log("=" * 60)

    if cand is None:
        cand = load_json(PATH_CANDIDATES, {})
    if not cand:
        log("候选池为空，请先跑 --stage meta")
        return []
    # 已采集的正文（可能尚未跑 chapters，为空即可）
    chapters_store = load_json(PATH_CHAPTERS, {})

    # ---------- 质量过滤 ----------
    # 规则（逐条对应实测发现的脏数据）：
    #   a) 页面不存在           → 排除
    #   b) 正文汉字 = 0 且无子页 → 空页，排除（如「侠义佳人」）
    #   c) 有子页但每页均字 < 200 → 子页是空壳/重定向，排除（如「金瓶梅」101 子页仅 1480 字）
    #   d) 作者为空              → 记为「佚名」，不排除（古籍多无署名）
    pool, dropped = {}, []
    for t, v in cand.items():
        if v.get("missing"):
            dropped.append((t, "页面不存在"))
            continue
        subs = int(v.get("subpages") or 0)
        hanzi = int(v.get("body_hanzi") or 0)
        est = int(v.get("est_word_count") or 0)

        intro = v.get("intro") or ""
        body_head = ""

        if hanzi == 0 and subs == 0:
            dropped.append((t, "空页面"))
            continue

        # 重定向页：正文写着「重定向到：…」，本身没有内容
        if is_redirect_page(intro, body_head):
            dropped.append((t, "重定向页"))
            continue

        # 消歧义页：只是个版本列表，不是一本书
        if is_disambiguation(intro, body_head, subs):
            dropped.append((t, "消歧义页（版本列表，非单一作品）"))
            continue

        if subs >= 5 and est / subs < 200:
            dropped.append((t, "子页均为空壳（%d 页仅 %d 字）" % (subs, est)))
            continue

        # 真实总字数 = 本页正文 + 子页字数（原先把子页书的本页字数漏掉了）
        total = hanzi + (est if subs > 0 else 0)
        if total < 300:
            dropped.append((t, "残页（合计仅 %d 字）" % total))
            continue
        v["total_word_count"] = total

        v["author_clean"] = clean_author(v.get("author"))
        pool[t] = v

    log("候选 %d 本 → 通过质量过滤 %d 本（排除 %d 本）"
        % (len(cand), len(pool), len(dropped)))
    for t, why in dropped:
        log("   排除 %-22s %s" % (t, why))

    # ---------- 按分类配额挑选 ----------
    # 说明：同一本书可能属于多个分类，按 QUOTA 顺序先到先得，保证每类都有货。
    picked, used = [], set()
    for cat, quota in QUOTA.items():
        cands = [t for t in pool if cat in pool[t].get("categories", []) and t not in used]
        # 排序：优先字数多的（完整作品而非残页）
        cands.sort(key=lambda t: -pool[t].get("total_word_count", 0))
        chosen = cands[:quota]
        for t in chosen:
            used.add(t)
            picked.append((cat, t))
        log("  %-8s 取 %2d / 候选 %2d" % (cat, len(chosen), len(cands)))

    # 配额之后仍有剩余候选：全部纳入（书目信息越全越好，正文另行控制）
    rest = [t for t in pool if t not in used]
    rest.sort(key=lambda t: -pool[t].get("total_word_count", 0))
    for t in rest:
        used.add(t)
        picked.append((pool[t].get("categories", ["白话短篇"])[0], t))
    if rest:
        log("  配额之外补齐 %d 本" % len(rest))

    # 正文书强制入选（否则 chapters.json 里的正文没有对应 book 行）
    ft = set(compute_fulltext_books(cand))
    forced = []
    for t in FULLTEXT_BOOKS:
        if t in pool and t not in used:
            forced.append((pool[t].get("categories", ["白话短篇"])[0], t))
            used.add(t)
    if forced:
        picked = forced + picked
        log("  强制纳入正文书 %d 本：%s" % (len(forced), "、".join(t for _, t in forced)))

    log("  最终选中 %d 本（其中配正文 %d 本）" % (len(picked), len(ft & set(pool))))
    log("最终选中 %d 本" % len(picked))

    # ---------- 转换体检：一次报全所有缺口，而不是遇到第一个就崩 ----------
    gaps = []
    for cat, t in picked:
        v = pool[t]
        for field, raw in (("title", t), ("author", v["author_clean"])):
            try:
                to_simple(raw)
            except ValueError as e:
                gaps.append("%-16s %-6s %s" % (t, field, e))
    if gaps:
        log("")
        log("!! 繁简映射缺口 %d 处，请补 T2S_PAIRS 后重跑：" % len(gaps))
        for g in gaps:
            log("   " + g)
        raise SystemExit(2)

    books = []
    for i, (cat, t) in enumerate(picked):
        v = pool[t]
        subs = int(v.get("subpages") or 0)
        # 简介属于正文性质，保留繁体原文（任务文档 8.4：正文不作转换）；
        # 半简半繁的混排比纯繁体更糟，故这里不做 to_simple。
        intro = (v.get("intro") or "").strip()
        if is_toc_intro(intro):
            # 目录型简介没有信息量，改用「作者+分类+字数」的结构化描述
            intro = "%s的%s作品，约%d字。" % (
                v["author_clean"], cat, int(v.get("total_word_count") or 0))
        # 有完整正文的书：字数/章数以 chapters.json 的实际采集结果为准。
        # 否则会拿「索引页字数」当全书字数（吶喊实测 2601 字 vs 实际 5.7 万字）。
        wc = int(v.get("total_word_count") or 0)
        cc = 0          # 仅采集正文的书有章节；其余为 0
        if t in chapters_store and chapters_store[t].get("chapters"):
            chs = chapters_store[t]["chapters"]
            wc = sum(c["word_count"] for c in chs)
            cc = len(chs)

        books.append({
            "seq": i + 1,
            "title": t,                                   # 繁体原文
            "title_simple": to_simple(t),                 # 简体（搜索/展示）
            "author": to_simple(v["author_clean"]),
            "intro": intro[:300],
            "category": cat,
            "word_count": wc,
            # chapter_count 只统计「真正入库的章节」；未采正文的书记 0，
            # 避免前端出现「说有 101 章但点进去是空的」。
            # 上游真实篇目数另存 upstream_sections，供文档说明用。
            "chapter_count": cc,
            "upstream_sections": subs,
            "source_url": source_url(t),
            "has_fulltext": t in ft,
        })

    save_json(PATH_BOOKS, books)
    log("")
    log("已写出 %d 本 → %s" % (len(books), PATH_BOOKS))
    for b in books[:5]:
        log("  %2d. %-14s %-8s %-6s 约%d字"
            % (b["seq"], b["title"], b["author"], b["category"], b["word_count"]))
    log("  ...")
    return books


# =====================================================================
# 阶段 3：3 本书完整章节
# =====================================================================

def chapter_list_for(book):
    """
    章节清单。两条路径：
      A. allpages + apprefix（章回体，如 紅樓夢/第001回）
      B. 目录页 ws-summary 里的链接（短篇集，如 吶喊）
    """
    subs = enum_subpages(book)
    if subs:
        # 过滤非正文页（凡例/序/附录 保留，它们是正常内容）
        return [("", s.split("/", 1)[1] if "/" in s else s, s) for s in subs]
    links = toc_links(book)
    if links:
        return [("", l, l) for l in links]
    # C. 单页作品（无子页、无目录）：整篇内容就在书籍页上，当作唯一一章
    #    这类书多为单篇短篇小说或笔记体的短篇集，估字数通常在 3 万字以内
    return [("", book, book)]


def stage_chapters():
    log("")
    log("=" * 60)
    log("阶段 chapters：采集 3 本书完整正文")
    log("=" * 60)

    store = load_json(PATH_CHAPTERS, {})
    ft_books = compute_fulltext_books()
    log("本轮正文书 %d 本" % len(ft_books))
    for book in ft_books:
        log("")
        log("--- 《%s》 ---" % book)

        if book in store and store[book].get("chapters"):
            log("  已有 %d 章（缓存），跳过列表枚举" % len(store[book]["chapters"]))
            existing = {c["title"]: c for c in store[book]["chapters"]}
            entries = chapter_list_for(book)
        else:
            entries = chapter_list_for(book)
            existing = {}
            log("  章节数 = %d" % len(entries))

        if not entries:
            log("  !! 未取到章节列表，跳过")
            continue

        chapters = []
        got = 0
        for idx, (volume, title, page) in enumerate(entries, 1):
            if title in existing:
                chapters.append(existing[title])
                continue

            info, real_page = fetch_page_robust(page)
            if info is None or info["body_hanzi"] < 50:
                log("     [%3d/%d] %-24s 内容过短/失败，跳过" % (idx, len(entries), title))
                continue
            if real_page != page:
                log("     [%3d/%d] %-24s 用半角标题命中：%s" % (idx, len(entries), title, real_page))

            clean_text = strip_nav_noise(info["body_text"], book)
            chapters.append({
                "chapter_no": len(chapters) + 1,
                "volume": volume,
                "title": title,
                "content": clean_text,              # 保留繁体原文（任务文档 8.4）
                "word_count": count_hanzi(clean_text),
            })
            got += 1
            if got % 10 == 0:
                log("     [%3d/%d] 已抓 %d 章，最近：%s" % (idx, len(entries), got, title))
                store[book] = {"book": book, "chapters": chapters}
                save_json(PATH_CHAPTERS, store)

        store[book] = {"book": book, "chapters": chapters}
        save_json(PATH_CHAPTERS, store)

        total_words = sum(c["word_count"] for c in chapters)
        log("  完成：%d 章，合计 %d 汉字" % (len(chapters), total_words))
        short = [c for c in chapters if c["word_count"] < 500]
        if short:
            log("  注意：%d 章字数 < 500（%s）"
                % (len(short), "、".join(c["title"] for c in short[:5])))

    log("")
    log("累计请求 %d 次" % REQUEST_COUNT)
    return store


# =====================================================================
# 繁 → 简（仅覆盖书名/作者/分类实际用到的字；任务文档 8.4 方案：手工可控）
# 写成「繁简」成对字符串，构建时校验：每个 token 长度必须为 2 且不得重复，
# 避免 dict 字面量的重复键静默覆盖。
# =====================================================================
T2S_PAIRS = """
紅红 樓楼 夢梦 國国 義义 傳传 遊游 記记 鏡镜 緣缘 殘残 誌志 異异 齋斋 齡龄
俠侠 劍剑 們们 兒儿 堅坚 報报 場场 塊块 宮宫 寶宝 廣广 後后 戲戏 斬斩
會会 東东 棗枣 樹树 漢汉 淨净 濟济 獨独 現现 畫画 發发 監监 筆笔 繡绣
續续 羅罗 聖圣 興兴 華华 萬万 藪薮 蘆芦 蟲虫 觀观 訣诀 許许 話话 語语
說说 談谈 諧谐 貓猫 負负 財财 載载 達达 遺遗 鄰邻 銀银 鋒锋 錄录 錢钱
鍾钟 鐵铁 鐸铎 閒闲 陽阳 雜杂 雲云 電电 韓韩 顛颠 顯显 飛飞 餘余 饉馑
饑饥 馗馗 馬马 鬧闹 齪龊 齷龌 爾尔 與与 於于 為为 這这 個个 們们 時时
長长 門门 問问 間间 開开 關关 無无 數数 應应 該该 對对 實实 點点 麼么
樣样 麼么 說说 讀读 書书 寫写 車车 馬马 鳥鸟 魚鱼 龍龙 鳳凤 龜龟 齒齿
歲岁 歷历 麗丽 農农 業业 產产 眾众 術术 衛卫 藝艺 節节 範范 類类 總总
紀纪 約约 級级 給给 統统 經经 綜综 綠绿 網网 緊紧 線线 練练 組组 細细
終终 絕绝 結结 絡络 絲丝 維维 綱纲 緒绪 緣缘 縣县 績绩 繁繁 織织 繭茧
繼继 續续 纏缠 罰罚 罪罪 置置 義义 習习 翻翻 聯联 聲声 職职 聽听 肅肃
腦脑 腳脚 腸肠 臉脸 臨临 舉举 舊旧 艱艰 艱艰 莊庄 華华 萬万 葉叶 著著
蘇苏 蘭兰 處处 號号 蟲虫 蠶蚕 血血 術术 衛卫 補补 裝装 裡里 製制 複复
裝装 襖袄 見见 規规 視视 親亲 覺觉 觀观 觸触 計计 訂订 認认 討讨 訓训
記记 講讲 證证 識识 譯译 議议 護护 讀读 變变 讓让 讚赞 谷谷 象象 貝贝
負负 財财 貨货 販贩 貪贪 責责 貴贵 買买 貸贷 費费 賊贼 資资 賓宾 賞赏
賜赐 賣卖 賤贱 質质 賬账 賭赌 購购 賽赛 贛赣 走走 趕赶 趨趋 足足 跡迹
踐践 車车 軍军 軒轩 軟软 軸轴 較较 載载 輔辅 輕轻 輛辆 輝辉 輩辈 輪轮
輸输 轉转 轟轰 農农 迴回 進进 遊游 運运 過过 達达 違违 遙遥 遠远 適适
選选 邏逻 郵邮 鄉乡 醫医 釋释 裡里 重重 野野 量量 金金 針针 釘钉 釣钓
鈴铃 鉛铅 銀银 銅铜 銘铭 銳锐 銷销 鋪铺 鋒锋 鋼钢 錦锦 錢钱 錫锡 錠锭
鍵键 鍾钟 鎊镑 鎖锁 鎮镇 鏡镜 鐘钟 鐵铁 鑄铸 鑰钥 鑽钻 長长 門门 閃闪
閉闭 開开 閒闲 間间 閩闽 閱阅 闆板 關关 闡阐 陽阳 陰阴 陳陈 陸陆 隊队
階阶 隨随 險险 隱隐 雙双 雜杂 雞鸡 離离 難难 電电 霧雾 靈灵 青青 靜静
非非 靠靠 面面 韻韵 頂顶 項项 順顺 須须 預预 頓顿 領领 頭头 頰颊 頸颈
頻频 顆颗 題题 額额 顏颜 願愿 類类 顧顾 顯显 風风 飛飞 飢饥 飯饭 飲饮
飼饲 飽饱 飾饰 餅饼 養养 餓饿 餘余 館馆 首首 香香 馬马 駕驾 騎骑 驚惊
驟骤 骨骨 體体 髮发 鬆松 鬥斗 魚鱼 鮮鲜 鳴鸣 鴻鸿 鵝鹅 鷹鹰 麗丽 麥麦
黃黄 點点 黨党 鼓鼓 鼠鼠 齒齿 齡龄 龍龙 龜龟 龐庞 戲戏 揀拣 掃扫 掛挂
採采 換换 揮挥 損损 搖摇 撐撑 擠挤 擔担 據据 擴扩 擺摆 攔拦 攝摄 攤摊
敗败 敵敌 斃毙 斷断 於于 時时 暢畅 曆历 曉晓 暫暂 樣样 標标 樞枢 樓楼
樂乐 標标 樹树 橋桥 機机 橫横 檢检 檯台 櫃柜 櫥橱 歐欧 歡欢 歲岁 歸归
殘残 殺杀 殼壳 毀毁 氣气 漢汉 湯汤 準准 溝沟 滅灭 滄沧 滬沪 滾滚 滿满
漁渔 漲涨 漸渐 漬渍 潔洁 潛潜 澀涩 濁浊 濃浓 濕湿 濟济 濤涛 濫滥 濱滨
瀏浏 瀉泻 瀋沈 瀾澜 灑洒 灘滩 灣湾 為为 烏乌 無无 煙烟 煩烦 熱热 燒烧
營营 燦灿 燭烛 爐炉 爭争 爺爷 牆墙 犧牺 狀状 狹狭 獄狱 獅狮 獎奖 獨独
獲获 獵猎 獸兽 獻献 環环 現现 瑪玛 璽玺 瓊琼 產产 畢毕 畫画 異异 當当
疊叠 療疗 瘋疯 癢痒 癱瘫 發发 盞盏 監监 盤盘 眾众 睏困 睜睁 盧卢 縣县
矯矫 礦矿 碼码 磚砖 礎础 礙碍 示示 社社 神神 祿禄 禍祸 福福 離离 種种
積积 稱称 穩稳 窮穷 竊窃 竅窍 豎竖 競竞 筆笔 筍笋 節节 範范 築筑 簡简
籃篮 籌筹 簽签 籤签 類类 粵粤 糧粮 糾纠 紅红 紀纪 純纯 紙纸 紛纷 素素
索索 緊紧 紫紫 累累 細细 終终 組组 結结 絕绝 給给 統统 絲丝 經经 綠绿
維维 綱纲 網网 緊紧 線线 練练 緣缘 編编 緩缓 締缔 練练 縣县 縫缝 總总
績绩 繁繁 織织 繡绣 繩绳 繪绘 繫系 繭茧 繳缴 繼继 續续 罷罢 翹翘 翻翻 耀耀
老老 聲声 職职 聽听 肅肃 腳脚 膚肤 臉脸 臨临 舉举 舊旧 藍蓝 藝艺 藥药
蘇苏 蘊蕴 蘭兰 處处 號号 蟲虫 蠟蜡 蠻蛮 血血 行行 衛卫 術术 衣衣 表表
被被 裁裁 裝装 裡里 褲裤 製制 複复 襖袄 見见 規规 視视 親亲 覺觉 觀观
觸触 言言 計计 訂订 認认 討讨 訓训 記记 講讲 證证 識识 譯译 議议 護护
讀读 變变 讓让 讚赞 谷谷 豆豆 象象 豪豪 貝贝 負负 財财 貢贡 貨货 販贩
貪贪 責责 貴贵 買买 貸贷 費费 貼贴 賊贼 賓宾 賜赐 賣卖 賤贱 質质 賭赌
購购 賽赛 走走 趕赶 足足 距距 跡迹 踐践 車车 軍军 較较 載载 輔辅 輕轻
輛辆 輝辉 輪轮 輸输 轉转 轟轰 農农 進进 遊游 運运 過过 達达 違违 遠远
適适 選选 邏逻 鄉乡 醫医 釋释 金金 針针 釣钓 銀银 銅铜 銳锐 銷销 鋒锋
鋼钢 錦锦 錢钱 鍵键 鍾钟 鎖锁 鎮镇 鏡镜 鐘钟 鐵铁 鑄铸 鑰钥 鑽钻 長长
門门 閃闪 閉闭 開开 閒闲 間间 閱阅 關关 陽阳 陰阴 陳陈 陸陆 隊队 階阶
隨随 險险 隱隐 雙双 雜杂 雞鸡 離离 難难 電电 霧雾 靈灵 靜静 靠靠 面面
韻韵 頂顶 項项 順顺 須须 預预 頓顿 領领 頭头 頸颈 顆颗 題题 額额 顏颜
願愿 類类 顧顾 顯显 風风 飛飞 飯饭 飲饮 飽饱 飾饰 養养 餓饿 餘余 館馆
馬马 駕驾 騎骑 驚惊 體体 髮发 鬆松 魚鱼 鮮鲜 鳴鸣 鵝鹅 鷹鹰 麗丽 麥麦
黃黄 點点 黨党 鼓鼓 鼠鼠 齒齿 齡龄 龍龙 龜龟 龐庞
偉伟 劉刘 吳吴 呂吕 嚴严 慶庆 楊杨 樸朴 滸浒 熾炽
燈灯 紳绅 諤谔 貫贯 邁迈 鑒鉴 閑闲 閒闲 陳陈 鶚鹗
薩萨 謝谢 禪禅 呉吴 曄晔 鴻鸿 濤涛 燁烨 銓铨 瑩莹
魯鲁 迅迅 沈沈 曽曾 島岛 嶼屿 吶呐 喊喊 唸念 歎叹 恆恒 慄栗 慾欲
"""


def _build_t2s():
    """构建繁→简表。恒等映射（繁简同字）直接跳过；真冲突则报错，绝不静默覆盖。"""
    table = {}
    for tok in T2S_PAIRS.split():
        if len(tok) != 2:
            raise ValueError("繁简映射 token 长度必须为 2：%r" % tok)
        trad, simp = tok[0], tok[1]
        if trad == simp:
            continue                      # 同字，无需映射
        if trad in table and table[trad] != simp:
            raise ValueError("繁简映射冲突：%s → %s / %s" % (trad, table[trad], simp))
        table[trad] = simp
    return table


T2S = _build_t2s()


# 常见繁体字兜底清单：to_simple 结果里出现这些字，说明映射表有缺口。
# 用途不是自动转换，而是「让缺口暴露成报错，而不是静默混进数据库」。
TRAD_RESIDUE = set(
    "偉劉吳呂嚴慶楊樸滸熾燈紳諤貫邁鑒閑閒陳鶚"
    "國義傳遊記鏡緣殘誌異齋齡俠劍們兒堅報場塊夢宮寶廣後戲斬會東"
    "漢淨濟獨現畫發監筆繡續羅聖興華萬藪蘆蟲觀訣許話語說談諧貓負"
    "財載達遺鄰銀鋒錄錢鍾鐵鐸陽雜雲電韓顛顯飛餘饑馬鬧齪齷紅樓"
    "夢滸魯貫樸齡櫻戰擊據隻雙離難雞霧靈靜響頁頂項順須預頓領頭"
    "薩謝禪呉鴻濤吶"
)


def to_simple(s):
    """繁 → 简。转换后若仍残留已知繁体字，直接抛错（不静默入库）。"""
    if not s:
        return s
    out = "".join(T2S.get(ch, ch) for ch in s)
    residue = [ch for ch in out if ch in TRAD_RESIDUE]
    if residue:
        raise ValueError("繁简转换残留繁体字 %s：%r → %r"
                         % ("".join(residue), s, out))
    return out


# =====================================================================
# 入口
# =====================================================================

def main():
    global _log_fh
    parser = argparse.ArgumentParser(
        description="书吧项目 · 维基文库数据采集爬虫（仅标准库，1 请求/秒）")
    parser.add_argument("--stage", choices=["meta", "books", "chapters"],
                        help="只跑某一阶段")
    parser.add_argument("--all", action="store_true", help="跑完 meta → books → chapters")
    args = parser.parse_args()

    if not args.stage and not args.all:
        parser.print_help()
        return

    _log_fh = open(PATH_LOG, "a", encoding="utf-8")
    log("")
    log("#" * 60)
    log("爬虫启动  %s" % time.strftime("%Y-%m-%d %H:%M:%S"))
    log("代理 = %s" % PROXY)
    log("UA   = %s" % USER_AGENT)
    log("#" * 60)

    try:
        if args.all or args.stage == "meta":
            stage_meta()
        if args.all or args.stage == "books":
            stage_books()
        if args.all or args.stage == "chapters":
            stage_chapters()
    finally:
        log("累计请求数 = %d" % REQUEST_COUNT)
        _log_fh.close()


if __name__ == "__main__":
    main()
