#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
采集候选书清单 + 抽取元数据（作者/简介/字数估算），落盘 candidates.json 供筛选。

仅用标准库；走代理 127.0.0.1:7897；严格 1 请求/秒。
本脚本只做「候选池」采集，不做最终 50 本选择。
"""
import json
import os
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

PROXY = "http://127.0.0.1:7897"
UA = "XueShuBaCourseProject/1.0 (student coursework; contact: 2024080910287@example.edu)"
API = "https://zh.wikisource.org/w/api.php"
OUT_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "output")
os.makedirs(OUT_DIR, exist_ok=True)

OPENER = urllib.request.build_opener(
    urllib.request.ProxyHandler({"http": PROXY, "https": PROXY})
)

# ---------------- 限速：全局 1 请求 / 秒 ----------------
_last_request_at = 0.0
REQUEST_COUNT = 0


def _throttle():
    global _last_request_at
    wait = 1.0 - (time.time() - _last_request_at)
    if wait > 0:
        time.sleep(wait)
    _last_request_at = time.time()


def api(params, retries=5):
    """带限速与重试的 API 调用。"""
    global REQUEST_COUNT
    p = dict(params)
    p.setdefault("format", "json")
    p.setdefault("formatversion", "2")
    url = API + "?" + urllib.parse.urlencode(p)
    last = None
    for attempt in range(1, retries + 1):
        _throttle()
        REQUEST_COUNT += 1
        try:
            req = urllib.request.Request(url, headers={"User-Agent": UA})
            with OPENER.open(req, timeout=60) as r:
                return json.loads(r.read().decode("utf-8"))
        except urllib.error.HTTPError as e:
            last = e
            if e.code == 429:
                time.sleep(2.0 * attempt)
            else:
                time.sleep(1.5 * attempt)
        except Exception as e:
            last = e
            time.sleep(1.5 * attempt)
    print(f"    [放弃] {last}", file=sys.stderr)
    return None


# ---------------- HTML 工具 ----------------
_DIV_TAG = re.compile(r"<(/?)div\b", re.I)


def find_div_end(html, start):
    """从 '<div' 起按深度配对，返回匹配 </div> 之后的偏移；失败 -1。"""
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
                close = html.find(">", m.start())
                return close + 1
        else:
            depth += 1
        i = m.end()
    return -1


def cut_block(html, marker):
    """切掉包含 marker 的整个 div 块。"""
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


_ENTITIES = [
    ("&nbsp;", " "), ("&lt;", "<"), ("&gt;", ">"), ("&amp;", "&"),
    ("&quot;", '"'), ("&#39;", "'"), ("&#91;", "["), ("&#93;", "]"),
    ("&#160;", " "), ("&#8203;", ""), ("&#95;", "_"), ("&#124;", "|"),
]


def html_to_text(html):
    t = re.sub(r"<script.*?</script>", " ", html, flags=re.S)
    t = re.sub(r"<style.*?</style>", " ", t, flags=re.S)
    t = re.sub(r'<sup[^>]*class="reference[^"]*"[^>]*>.*?</sup>', "", t, flags=re.S)
    t = re.sub(r"<[^>]+>", "", t)
    for a, b in _ENTITIES:
        t = t.replace(a, b)
    t = re.sub(r"[ \t\u3000]+", " ", t)
    t = re.sub(r"\n\s*\n+", "\n", t)
    return t.strip()


def count_hanzi(s):
    return len(re.findall(r"[\u4e00-\u9fff]", s))


# ---------------- 元数据抽取 ----------------
_NAV_JUNK = re.compile(
    r"^(←|→|回目录　下一回|回目录 下一回|目錄|目录)$"
)


def extract_author(html):
    m = re.search(r'作者[：:]\s*</span>\s*<a[^>]*>([^<]+)</a>', html)
    if m:
        return m.group(1).strip()
    m = re.search(r'title="Author:([^"]+)"', html)
    if m:
        return urllib.parse.unquote(m.group(1)).strip()
    return ""


def extract_intro(html):
    """从 headerContainer 里挖简介文本；挖不到就返回空串。"""
    pos = html.find('id="headerContainer"')
    if pos < 0:
        return ""
    s = html.rfind("<div", 0, pos)
    e = find_div_end(html, s)
    if s < 0 or e < 0:
        return ""
    head = html[s:e]
    txt = html_to_text(head)

    # 剔除导航/署名/日期/姊妹计划等噪声行
    drop_patterns = [
        r"^作者[：:]",
        r"^[←→]$",
        r"^\d{4}年",
        r"^發表於",
        r"^发表于",
        r"^本作品收錄於",
        r"^姊妹计划",
        r"^相关导览",
        r"^参阅维基百科",
        r"^閲文言維基大典",
        r"^版本信息$",
        r"^本文",
        r"^此[朝明朝清]作品",
        r"^这部作品",
    ]
    keep = []
    for line in txt.split("\n"):
        line = line.strip()
        if not line:
            continue
        if any(re.match(p, line) for p in drop_patterns):
            continue
        if len(line) < 4:
            continue
        keep.append(line)
    intro = " ".join(keep)
    intro = re.sub(r"\s+", " ", intro).strip()
    # 太短或明显是导航的不算简介
    if count_hanzi(intro) < 20:
        return ""
    return intro


def page_text(page):
    """返回 (正文text, 原始html)。正文 = 切掉 headerContainer 与版权区。"""
    d = api({"action": "parse", "page": page, "prop": "text",
             "disablelimitreport": "1", "disableeditsection": "1"})
    if not d or "parse" not in d:
        return "", ""
    html = d["parse"].get("text", "")

    # 版权区
    cut = html.find('class="licenseContainer')
    if cut < 0:
        cut = html.find('class="licensetpl')
    if cut > 0:
        cs = html.rfind("<div", 0, cut)
        if cs > 0:
            html = html[:cs]

    body_html = cut_block(html, 'id="headerContainer"')
    return html_to_text(body_html), html


def page_size(page):
    d = api({"action": "query", "prop": "info", "titles": page})
    if not d:
        return 0
    for p in d.get("query", {}).get("pages", []):
        return int(p.get("length") or 0)
    return 0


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


def enum_subpages(book):
    d = api({"action": "query", "list": "allpages",
             "apprefix": book + "/", "aplimit": "500"})
    if not d:
        return []
    return [p["title"] for p in d.get("query", {}).get("allpages", [])]


if __name__ == "__main__":
    CATEGORIES = {
        "白話短篇小說": "白话短篇",
        "志怪小說": "志怪",
        "武俠小說": "武侠",
        "演義小說": "演义",
        "神魔小说": "神魔",
        "譴責小說": "谴责",
        "筆記小說": "笔记",
        "科幻小說": "科幻",
    }
    # 古典长篇：固定候选，逐个验证存在性
    CLASSICS = ["紅樓夢", "三國演義", "水滸傳", "西遊記", "金瓶梅", "儒林外史",
                "三國志演義", "水滸全傳"]

    cands = {}
    print("=== 1) 分类成员采集 ===")
    for cat, label in CATEGORIES.items():
        members = category_members("Category:" + cat)
        print(f"  {cat}({label}): {len(members)} 个")
        for t in members:
            cands.setdefault(t, {"categories": []})
            cands[t]["categories"].append(label)

    print(f"\n候选总数（去重）= {len(cands)}")
    with open(os.path.join(OUT_DIR, "candidates_raw.json"), "w", encoding="utf-8") as f:
        json.dump(cands, f, ensure_ascii=False, indent=2)
    print("已写 candidates_raw.json")
    print(f"累计请求数 = {REQUEST_COUNT}")
