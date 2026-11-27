(function () {
    const toastEl = document.getElementById('toast');
    let toastTimer = null;

    function toast(message) {
        if (!toastEl) return;
        toastEl.textContent = message;
        toastEl.classList.add('show');
        clearTimeout(toastTimer);
        toastTimer = setTimeout(() => toastEl.classList.remove('show'), 2200);
    }

    async function postBehavior(productId, type, source) {
        const res = await fetch('/api/behaviors', {
            method: 'POST',
            headers: {'Content-Type': 'application/json'},
            body: JSON.stringify({productId: Number(productId), type: type, source: source || 'web'})
        });
        if (!res.ok) {
            throw new Error('request failed');
        }
        return res.json();
    }

    function updateFavoriteBadge(delta) {
        const link = document.querySelector('.icon-link');
        if (!link) return;
        let badge = link.querySelector('.badge');
        let count = badge ? parseInt(badge.textContent, 10) || 0 : 0;
        count += delta;
        if (count <= 0) {
            if (badge) badge.remove();
            return;
        }
        if (!badge) {
            badge = document.createElement('span');
            badge.className = 'badge';
            link.appendChild(badge);
        }
        badge.textContent = count;
    }

    document.addEventListener('click', async function (event) {
        const fav = event.target.closest('[data-fav]');
        if (fav) {
            event.preventDefault();
            event.stopPropagation();
            const id = fav.dataset.id;
            try {
                const data = await postBehavior(id, 'FAVORITE', 'web');
                if (data.ok) {
                    fav.classList.toggle('on', data.favorite);
                    updateFavoriteBadge(data.favorite ? 1 : -1);
                    toast(data.favorite ? (data.guest ? '已收藏到演示账号' : '已加入收藏') : '已取消收藏');
                }
            } catch (e) {
                toast('操作失败，请稍后再试');
            }
            return;
        }

        const dislike = event.target.closest('[data-dislike]');
        if (dislike) {
            event.preventDefault();
            event.stopPropagation();
            const id = dislike.dataset.id;
            try {
                const data = await postBehavior(id, 'DISLIKE', 'web');
                if (data.ok) {
                    toast(data.guest ? '已减少此类推荐（演示账号）' : '已减少此类推荐');
                    const card = dislike.closest('.pcard');
                    if (card) {
                        card.style.transition = 'opacity .2s, transform .2s';
                        card.style.opacity = '0';
                        card.style.transform = 'scale(.96)';
                        setTimeout(() => card.remove(), 220);
                    } else if (window.location.pathname.startsWith('/product/')) {
                        setTimeout(() => window.location.href = '/', 650);
                    }
                }
            } catch (e) {
                toast('操作失败，请稍后再试');
            }
        }
    });

    document.addEventListener('click', function (event) {
        const link = event.target.closest('[data-track]');
        if (!link || event.target.closest('[data-fav]') || event.target.closest('[data-dislike]')) {
            return;
        }
        const id = link.dataset.id;
        if (!id) return;
        const payload = JSON.stringify({productId: Number(id), type: 'CLICK', source: 'web'});
        if (navigator.sendBeacon) {
            navigator.sendBeacon('/api/behaviors', new Blob([payload], {type: 'application/json'}));
        }
    });

    const viewId = document.body.dataset.viewId;
    if (viewId) {
        setTimeout(function () {
            fetch('/api/behaviors', {
                method: 'POST',
                headers: {'Content-Type': 'application/json'},
                body: JSON.stringify({productId: Number(viewId), type: 'VIEW', source: 'detail'})
            }).catch(function () {});
        }, 600);
    }

    document.querySelectorAll('[data-demo-user]').forEach(function (button) {
        button.addEventListener('click', function () {
            const userInput = document.querySelector('input[name="username"]');
            const passInput = document.querySelector('input[name="password"]');
            if (userInput) userInput.value = button.dataset.demoUser;
            if (passInput) passInput.value = button.dataset.demoPass || 'demo123';
            if (userInput) userInput.focus();
        });
    });
})();
