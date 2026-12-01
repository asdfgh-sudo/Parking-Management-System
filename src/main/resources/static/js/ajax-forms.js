/* ajax-forms.js — 全站表单 AJAX 原地提交
 *
 * 所有 method="post" 的表单自动改为 AJAX 提交，不再整页跳转：
 * - 后端若仍重定向回本页面：提取 ?msg= 提示，用 sessionStorage 暂存后原地刷新当前页
 * - 后端若重定向到其他页面（如登录页）：跟随跳转到目标页
 * - 表单加 data-ajax="off" 可跳过（登录/注册等需要原生跳转的页面）
 * - 提交失败：按钮恢复，页面内显示错误提示，不刷新
 */
(function () {
    'use strict';

    var MSG_KEY = 'ajax_msg';

    /* 获取/创建页面内提示条（#ajaxMsg） */
    function ensureBox() {
        var box = document.getElementById('ajaxMsg');
        if (!box) {
            box = document.createElement('div');
            box.id = 'ajaxMsg';
            box.className = 'alert alert-info py-2 mb-3';
            box.style.cssText = 'font-size:13px;border-radius:10px;';
            box.setAttribute('role', 'alert');
            box.innerHTML = '<i class="bi bi-info-circle me-1"></i><span id="ajaxMsgText"></span>';
            var target = document.querySelector('.app-body')
                || document.querySelector('.content-area')
                || document.querySelector('main')
                || document.body;
            target.insertBefore(box, target.firstChild);
        }
        return box;
    }

    /* 页面内直接显示消息（不刷新） */
    function showMsg(text, isError) {
        var box = ensureBox();
        box.classList.remove('alert-danger', 'alert-warning', 'alert-success');
        box.classList.add(isError ? 'alert-danger' : 'alert-info');
        box.querySelector('#ajaxMsgText').textContent = text;
        box.style.display = '';
    }

    /* 页面加载时展示上一次 AJAX 提交暂存的结果消息 */
    function showStoredMsg() {
        var msg = null;
        try {
            msg = sessionStorage.getItem(MSG_KEY);
            if (msg) sessionStorage.removeItem(MSG_KEY);
        } catch (e) { return; }
        if (msg) showMsg(msg, false);
    }

    /* 判断 url 是否为当前页面（同源同路径） */
    function isSamePage(url) {
        try {
            var a = new URL(url, window.location.href);
            return a.origin === window.location.origin
                && a.pathname === window.location.pathname;
        } catch (e) { return false; }
    }

    /* 绑定单个表单 */
    function bind(form) {
        form.addEventListener('submit', function (e) {
            e.preventDefault();
            var btn = form.querySelector('button[type="submit"]');
            var oldDisabled = btn ? btn.disabled : false;
            var oldHtml = btn ? btn.innerHTML : '';
            if (btn) {
                btn.disabled = true;
                btn.innerHTML = '<i class="bi bi-hourglass-split me-1"></i>提交中...';
            }

            fetch(form.getAttribute('action'), { method: 'POST', body: new FormData(form) })
                .then(function (res) {
                    var finalUrl = res.url || form.getAttribute('action');
                    var msg = null;
                    try { msg = new URL(finalUrl).searchParams.get('msg'); } catch (err) { }
                    if (isSamePage(finalUrl)) {
                        if (msg) { try { sessionStorage.setItem(MSG_KEY, msg); } catch (err) { } }
                        window.location.reload();
                    } else {
                        window.location.href = finalUrl;
                    }
                })
                .catch(function () {
                    if (btn) { btn.disabled = oldDisabled; btn.innerHTML = oldHtml; }
                    showMsg('提交失败，请重试', true);
                });
        });
    }

    document.addEventListener('DOMContentLoaded', function () {
        showStoredMsg();
        var forms = document.querySelectorAll('form[method="post"]');
        for (var i = 0; i < forms.length; i++) {
            if (forms[i].getAttribute('data-ajax') === 'off') continue;
            bind(forms[i]);
        }
    });
})();
