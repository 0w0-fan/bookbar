/* 书吧 · 阅读器脚本：字号 / 背景 / 阅读进度自动保存 */
(function () {
    'use strict';

    var paper = document.getElementById('readerPaper');
    var ctx = document.getElementById('readerCtx');
    if (!paper || !ctx) { return; }

    var bookId = ctx.getAttribute('data-book-id');
    var chapterId = ctx.getAttribute('data-chapter-id');
    var chapterNo = parseInt(ctx.getAttribute('data-chapter-no') || '1', 10);
    var total = parseInt(ctx.getAttribute('data-total') || '1', 10);
    var loggedIn = ctx.getAttribute('data-logged-in') === 'true';

    /* ---------------- 字号 ---------------- */
    var MIN = 14, MAX = 28, DEFAULT = 18;
    var size = parseInt(localStorage.getItem('reader.fontSize') || DEFAULT, 10);
    if (isNaN(size)) { size = DEFAULT; }

    function applySize() {
        size = Math.max(MIN, Math.min(MAX, size));
        paper.style.fontSize = size + 'px';
        localStorage.setItem('reader.fontSize', String(size));
    }
    applySize();

    document.querySelectorAll('[data-font]').forEach(function (btn) {
        btn.addEventListener('click', function () {
            var act = btn.getAttribute('data-font');
            if (act === 'inc') { size += 2; }
            else if (act === 'dec') { size -= 2; }
            else { size = DEFAULT; }
            applySize();
        });
    });

    /* ---------------- 背景主题 ---------------- */
    var theme = localStorage.getItem('reader.theme') || 'paper';
    function applyTheme() {
        document.body.setAttribute('data-theme', theme);
        localStorage.setItem('reader.theme', theme);
    }
    applyTheme();

    document.querySelectorAll('[data-theme]').forEach(function (btn) {
        btn.addEventListener('click', function () {
            theme = btn.getAttribute('data-theme') || 'paper';
            applyTheme();
        });
    });

    /* ---------------- 阅读进度自动保存 ---------------- */
    function csrfHeaders() {
        var t = document.querySelector('meta[name="_csrf"]');
        var h = document.querySelector('meta[name="_csrf_header"]');
        var headers = { 'Content-Type': 'application/x-www-form-urlencoded' };
        if (t && h) { headers[h.getAttribute('content')] = t.getAttribute('content'); }
        return headers;
    }

    function saveProgress() {
        if (!loggedIn) { return; }
        // 百分比按「读到第几章」估算：读完当前章即 chapterNo/total
        var percent = total > 0 ? (chapterNo / total * 100).toFixed(2) : 0;
        fetch('/api/progress', {
            method: 'POST',
            headers: csrfHeaders(),
            credentials: 'same-origin',
            body: 'bookId=' + encodeURIComponent(bookId)
                + '&chapterId=' + encodeURIComponent(chapterId)
                + '&percent=' + encodeURIComponent(percent)
        }).catch(function () { /* 进度保存失败不打断阅读 */ });
    }

    // 进入页面先存一次（记录「读到这一章」）
    saveProgress();
    // 停留 3 秒后再存一次，满足「停留后刷新进度仍在」的验收要求
    setTimeout(saveProgress, 3000);
    // 离开页面前补存
    window.addEventListener('beforeunload', saveProgress);

    /* ---------------- 键盘左右翻页 ---------------- */
    document.addEventListener('keydown', function (e) {
        if (e.target.tagName === 'INPUT' || e.target.tagName === 'TEXTAREA') { return; }
        var nav = document.querySelectorAll('.reader-nav a');
        if (e.key === 'ArrowLeft' && nav.length >= 1) {
            var prev = nav[0];
            if (prev && prev.textContent.indexOf('上一章') >= 0) { prev.click(); }
        } else if (e.key === 'ArrowRight') {
            var next = nav[nav.length - 1];
            if (next && next.textContent.indexOf('下一章') >= 0) { next.click(); }
        }
    });
})();
