/* 书吧 · 前台页面脚本：书架按钮、书评发表 */
(function () {
    'use strict';

    // 取 CSRF 令牌：开启 CSRF 后所有 POST/DELETE 必须带上，否则 403
    function csrf() {
        var t = document.querySelector('meta[name="_csrf"]');
        var h = document.querySelector('meta[name="_csrf_header"]');
        var headers = { 'Content-Type': 'application/x-www-form-urlencoded' };
        if (t && h) {
            headers[h.getAttribute('content')] = t.getAttribute('content');
        }
        return headers;
    }

    function post(url, body) {
        return fetch(url, {
            method: 'POST',
            headers: csrf(),
            credentials: 'same-origin',
            body: body
        });
    }

    /* ---------------- 加入 / 移出书架 ---------------- */
    var shelfBtn = document.getElementById('shelfBtn');
    if (shelfBtn) {
        shelfBtn.addEventListener('click', function () {
            var bookId = shelfBtn.getAttribute('data-book-id');
            var inShelf = shelfBtn.getAttribute('data-in-shelf') === 'true';
            var url = inShelf ? ('/api/bookshelf/' + bookId) : '/api/bookshelf';
            var opts = inShelf
                ? { method: 'DELETE', headers: csrf(), credentials: 'same-origin' }
                : { method: 'POST', headers: csrf(), credentials: 'same-origin',
                    body: 'bookId=' + encodeURIComponent(bookId) };

            fetch(url, opts).then(function (r) {
                // 未登录会被 Security 拦到登录页，fetch 拿到的是重定向后的 HTML
                if (r.redirected && r.url.indexOf('/login') >= 0) {
                    window.location.href = '/login';
                    return null;
                }
                if (r.status === 401 || r.status === 403) {
                    window.location.href = '/login';
                    return null;
                }
                return r.json();
            }).then(function (data) {
                if (!data) { return; }
                if (data.code === 200) {
                    var nowIn = !inShelf;
                    shelfBtn.setAttribute('data-in-shelf', String(nowIn));
                    shelfBtn.textContent = nowIn ? '已在书架' : '加入书架';
                } else {
                    alert(data.msg || '操作失败');
                }
            }).catch(function () {
                window.location.href = '/login';
            });
        });
    }

    /* ---------------- 发表书评 ---------------- */
    var commentBtn = document.getElementById('commentBtn');
    if (commentBtn) {
        commentBtn.addEventListener('click', function () {
            var input = document.getElementById('commentInput');
            var msg = document.getElementById('commentMsg');
            var bookId = commentBtn.getAttribute('data-book-id');
            var content = (input.value || '').trim();
            if (!content) {
                msg.textContent = '请先写点什么';
                return;
            }
            post('/api/books/' + bookId + '/comments',
                 'content=' + encodeURIComponent(content))
                .then(function (r) {
                    if (r.redirected || r.status === 401) {
                        window.location.href = '/login';
                        return null;
                    }
                    return r.json();
                })
                .then(function (data) {
                    if (!data) { return; }
                    if (data.code !== 200) {
                        msg.textContent = data.msg || '发表失败';
                        return;
                    }
                    // 成功后把新书评插到列表顶部，不必整页刷新
                    var list = document.getElementById('commentList');
                    var li = document.createElement('li');
                    var head = document.createElement('div');
                    head.className = 'comment-head';
                    var who = document.createElement('span');
                    who.className = 'comment-user';
                    who.textContent = data.data.nickname || '我';
                    var when = document.createElement('span');
                    when.className = 'comment-time';
                    when.textContent = '刚刚';
                    head.appendChild(who);
                    head.appendChild(when);
                    var text = document.createElement('p');
                    text.className = 'comment-text';
                    text.textContent = data.data.content;
                    li.appendChild(head);
                    li.appendChild(text);
                    list.insertBefore(li, list.firstChild);

                    input.value = '';
                    msg.textContent = '发表成功';
                })
                .catch(function () {
                    msg.textContent = '网络异常，请重试';
                });
        });
    }
})();
