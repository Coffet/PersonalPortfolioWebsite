(() => {
    const loader = document.getElementById('site-loader');
    const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    let leaving = false;
    const playedVariant = sessionStorage.getItem('portfolioIntroAt');
    const alreadyPlayed = playedVariant === 'chips' || playedVariant === '1';
    if (alreadyPlayed) {
        loader.remove();
        leaving = true;
    }

    const pageReady = new Promise((resolve) => {
        if (document.readyState === 'complete') resolve();
        else window.addEventListener('load', resolve, { once: true });
    });

    const imageReady = new Promise((resolve) => {
        if (reducedMotion || alreadyPlayed) {
            resolve();
            return;
        }
        const image = new Image();
        image.className = 'site-loader__gif';
        image.alt = '';
        image.addEventListener('load', () => {
            if (!leaving) {
                loader.appendChild(image);
                loader.classList.add('has-gif');
            }
            resolve();
        }, { once: true });
        image.addEventListener('error', () => {
            console.error('Unable to load the spinning chip GIF.');
            resolve();
        }, { once: true });
        image.src = new URL('assets/images/potato-chip.gif', document.baseURI).toString();
    });

    const ready = pageReady.then(() => new Promise((resolve) => {
        const timeout = window.setTimeout(() => {
            console.warn('The spinning chip GIF is taking too long to load.');
            resolve();
        }, 4000);
        imageReady.then(() => {
            window.clearTimeout(timeout);
            resolve();
        });
    }));

    const remove = () => {
        if (leaving) return;
        leaving = true;
        loader.remove();
    };

    window.portfolioLoader = {
        ready,
        leave: () => new Promise((resolve) => {
            loader.querySelector('.site-loader__status').textContent = 'Portfolio loaded';
            loader.classList.add('is-leaving');
            window.setTimeout(() => {
                remove();
                resolve();
            }, reducedMotion ? 0 : 550);
        }),
        remove,
    };

    ready.then(() => {
        window.setTimeout(() => {
            if (!window.portfolioIntroStarted) {
                console.error('Portfolio intro could not start; showing the page without animation.');
                document.body.classList.add('has-settled-header', 'intro-fallback');
                remove();
            }
        }, 1500);
    });
})();
