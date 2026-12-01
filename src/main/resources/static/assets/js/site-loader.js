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

    const staticChipUrl = new URL('assets/images/potato-chip-static.png', document.baseURI).toString();

    const imageReady = new Promise((resolve) => {
        if (alreadyPlayed) {
            resolve();
            return;
        }
        const append = (url, className) => {
            const image = new Image();
            image.className = className;
            image.alt = '';
            image.addEventListener('load', () => {
                if (!leaving) {
                    loader.appendChild(image);
                }
                resolve();
            }, { once: true });
            image.addEventListener('error', () => {
                console.error('Unable to load the intro chip image.');
                resolve();
            }, { once: true });
            image.src = url;
        };

        // Reduced motion gets the still chip, never the spinning GIF.
        if (reducedMotion) {
            append(staticChipUrl, 'site-loader__static');
            return;
        }

        const gif = new Image();
        gif.className = 'site-loader__gif';
        gif.alt = '';
        gif.addEventListener('load', () => {
            if (!leaving) {
                loader.appendChild(gif);
            }
            resolve();
        }, { once: true });
        gif.addEventListener('error', () => {
            console.warn('Spinning chip GIF unavailable; showing the static chip instead.');
            append(staticChipUrl, 'site-loader__static');
        }, { once: true });
        gif.src = new URL('assets/images/potato-chip.gif', document.baseURI).toString();
    });

    const ready = pageReady.then(() => new Promise((resolve) => {
        const timeout = window.setTimeout(() => {
            console.warn('The intro chip image is taking too long to load.');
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
