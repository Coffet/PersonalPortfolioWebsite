document.addEventListener('DOMContentLoaded', () => {
    window.portfolioIntroStarted = true;
    const introEnabled = document.body.dataset.introEnabled === 'true';
    const introVariant = document.body.dataset.introVariant;
    const introReducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    if (introEnabled && introVariant === 'chips' && !window.portfolioLoader) {
        console.error('Unable to load the portfolio loader.');
        document.getElementById('site-loader')?.remove();
    }
    if (typeof gsap === 'undefined' || typeof ScrollTrigger === 'undefined') {
        console.error('Portfolio animations could not load; showing the page without animation.');
        document.body.classList.add('has-settled-header', 'intro-fallback');
        window.portfolioLoader?.remove();
        return;
    }
    const projectDataScript = document.getElementById('work-projects-data');
    let WORK_PROJECTS = {};
    if (projectDataScript?.textContent?.trim()) {
        try {
            WORK_PROJECTS = JSON.parse(projectDataScript.textContent);
        } catch (error) {
            console.error('Unable to parse work project data.', error);
        }
    }
    gsap.registerPlugin(ScrollTrigger);

    const header = document.getElementById('header');
    const headerBg = document.querySelector('.header-bg');
    const colorPanels = document.querySelectorAll('.color-panel');
    const logo = document.getElementById('logo');
    const navLinks = document.getElementById('nav-links');
    const mainContent = document.getElementById('main-content');
    const isMobile = window.innerWidth <= 768;
    const barInset = isMobile ? '8px' : '30px';
    const statusInset = isMobile ? '16px' : '45px';
    const headerHeight = '75px';
    const logoSize = isMobile ? '70px' : '70px';
    // Mobile always gets the simplified chip -> logo sequence; desktop keeps the
    // full panorama intro unless reduced motion is requested.
    const chipIntroSimplified = isMobile || introReducedMotion;

    const setIntroHeight = () => {
        if (window.innerWidth > 768) return;
        const h = window.visualViewport?.height ?? window.innerHeight;
        document.documentElement.style.setProperty('--intro-screen-height', `${h}px`);
    };

    setIntroHeight();

    const onIntroViewportChange = () => setIntroHeight();
    window.visualViewport?.addEventListener('resize', onIntroViewportChange);
    window.addEventListener('orientationchange', onIntroViewportChange);
    window.addEventListener('resize', onIntroViewportChange);

    const stopIntroViewportWatch = () => {
        window.visualViewport?.removeEventListener('resize', onIntroViewportChange);
        window.removeEventListener('orientationchange', onIntroViewportChange);
        window.removeEventListener('resize', onIntroViewportChange);
    };

    const INTRO_KEY = 'portfolioIntroAt';
    localStorage.removeItem(INTRO_KEY);

    const shouldSkipIntro = () => {
        const playedVariant = sessionStorage.getItem(INTRO_KEY);
        return playedVariant === introVariant || (playedVariant === '1' && introVariant === 'chips');
    };

    const markIntroPlayed = () => {
        sessionStorage.setItem(INTRO_KEY, introVariant);
        localStorage.removeItem(INTRO_KEY);
    };

    const lockIntroScroll = () => {
        document.documentElement.classList.add('intro-lock');
        document.body.classList.add('intro-lock');
    };

    const unlockIntroScroll = () => {
        document.documentElement.classList.remove('intro-lock');
        document.body.classList.remove('intro-lock');
    };

    let introTl = null;
    let introFinished = false;

    const restoreTicker = () => {
        gsap.ticker.lagSmoothing(500, 33);
    };

    const finishIntro = () => {
        if (introFinished) {
            return;
        }
        introFinished = true;
        restoreTicker();
        stopIntroViewportWatch();
        unlockIntroScroll();
        document.body.style.overflow = 'auto';
        document.body.style.overflowX = 'hidden';
        initScrollAnimations();
        markIntroPlayed();
    };

    function initScrollAnimations() {
        const fadeUpElements = document.querySelectorAll('.fade-up');
        const revealLine = window.innerHeight * 0.85;

        fadeUpElements.forEach((el) => {
            const alreadyInView = el.getBoundingClientRect().top < revealLine;
            const tween = {
                y: 0,
                opacity: 1,
                duration: 1,
                ease: "power3.out",
            };

            if (alreadyInView) {
                gsap.to(el, tween);
            } else {
                tween.scrollTrigger = {
                    trigger: el,
                    start: "top 85%",
                    toggleActions: "play none none none"
                };
                gsap.to(el, tween);
            }
        });
    }

    function initCursorBloom() {
        const bloomCards = document.querySelectorAll('.social-card, .work-card');

        bloomCards.forEach((card) => {
            const rect = () => card.getBoundingClientRect();
            const workBody = card.querySelector('.work-body');
            const center = () => {
                const bounds = rect();
                return { x: bounds.width / 2, y: bounds.height / 2 };
            };

            let target = center();
            let primary = center();
            let trail = center();
            let frameId = null;
            let hovering = false;

            const render = () => {
                primary.x += (target.x - primary.x) * 0.18;
                primary.y += (target.y - primary.y) * 0.18;
                trail.x += (primary.x - trail.x) * 0.1;
                trail.y += (primary.y - trail.y) * 0.1;

                card.style.setProperty('--cursor-x', `${primary.x}px`);
                card.style.setProperty('--cursor-y', `${primary.y}px`);
                card.style.setProperty('--cursor-x-2', `${trail.x}px`);
                card.style.setProperty('--cursor-y-2', `${trail.y}px`);

                if (workBody) {
                    const cardBounds = rect();
                    const bodyBounds = workBody.getBoundingClientRect();
                    const offsetX = bodyBounds.left - cardBounds.left;
                    const offsetY = bodyBounds.top - cardBounds.top;
                    const clamp = (value, min, max) => Math.min(Math.max(value, min), max);
                    const bodyPrimaryX = clamp(primary.x - offsetX, 0, bodyBounds.width);
                    const bodyPrimaryY = clamp(primary.y - offsetY, 0, bodyBounds.height);
                    const bodyTrailX = clamp(trail.x - offsetX, 0, bodyBounds.width);
                    const bodyTrailY = clamp(trail.y - offsetY, 0, bodyBounds.height);

                    workBody.style.setProperty('--cursor-x', `${bodyPrimaryX}px`);
                    workBody.style.setProperty('--cursor-y', `${bodyPrimaryY}px`);
                    workBody.style.setProperty('--cursor-x-2', `${bodyTrailX}px`);
                    workBody.style.setProperty('--cursor-y-2', `${bodyTrailY}px`);
                }

                const settled =
                    Math.abs(target.x - primary.x) < 0.5 &&
                    Math.abs(target.y - primary.y) < 0.5 &&
                    Math.abs(primary.x - trail.x) < 0.5 &&
                    Math.abs(primary.y - trail.y) < 0.5;

                if (!hovering && settled) {
                    frameId = null;
                    return;
                }

                frameId = window.requestAnimationFrame(render);
            };

            const start = () => {
                if (frameId !== null) return;
                frameId = window.requestAnimationFrame(render);
            };

            const setCursorPosition = (event) => {
                const rect = card.getBoundingClientRect();
                target = {
                    x: event.clientX - rect.left,
                    y: event.clientY - rect.top,
                };
                hovering = true;
                start();
            };

            card.addEventListener('pointerenter', (event) => {
                hovering = true;
                setCursorPosition(event);
            });
            card.addEventListener('pointermove', setCursorPosition);
            card.addEventListener('pointerleave', () => {
                hovering = false;
                target = center();
                start();
            });
        });
    }

    async function fetchEncouragementFromInternet() {
        const controller = new AbortController();
        const timeout = window.setTimeout(() => controller.abort(), 4000);

        try {
            // Allowed by current CSP: connect-src 'self' https://api.github.com
            const response = await fetch('https://api.github.com/zen', {
                method: 'GET',
                cache: 'no-store',
                signal: controller.signal,
            });

            if (!response.ok) {
                return 'Keep going. Your next project is on the way.';
            }

            const text = (await response.text()).replace(/\s+/g, ' ').trim();
            return text || 'Keep going. Your next project is on the way.';
        } catch (_) {
            return 'Keep going. Your next project is on the way.';
        } finally {
            window.clearTimeout(timeout);
        }
    }

    function hydrateWorkCardsFromMap() {
        const workGrid = document.getElementById('work-grid');
        if (!workGrid) return;

        const defaultCardGradient = 'linear-gradient(180deg, #d0d0d0 0%, #8d8d8d 100%)';
        const projectEntries = Object.entries(WORK_PROJECTS);

        workGrid.replaceChildren();

        if (projectEntries.length === 0) {
            const emptyWrap = document.createElement('div');
            emptyWrap.className = 'work-empty-message';

            const emptyTitle = document.createElement('p');
            emptyTitle.className = 'work-empty-title';
            emptyTitle.textContent = 'No projects yet. I will add them soon. I promise!';

            const emptySub = document.createElement('p');
            emptySub.className = 'work-empty-encouragement';
            emptySub.textContent = 'Fetching encouragement from the internet...';

            emptyWrap.append(emptyTitle, emptySub);
            workGrid.appendChild(emptyWrap);
            fetchEncouragementFromInternet().then((line) => {
                emptySub.textContent = line;
            });
            return;
        }

        projectEntries.forEach(([projectId, project]) => {
            const card = document.createElement('article');
            card.className = 'work-card';
            card.dataset.projectId = projectId;

            const mediaEl = document.createElement('div');
            mediaEl.className = 'work-media';
            mediaEl.setAttribute('aria-hidden', 'true');

            const fallbackImage = (project.fallbackImage || project.image || '').trim();
            const cardImage = (project.cardImage || fallbackImage).trim();
            const cardImageScale =
                typeof project.cardImageScale === 'number' && project.cardImageScale > 0
                    ? Math.min(project.cardImageScale, 1)
                    : 1;
            const cardGradient = project.cardGradient || defaultCardGradient;
            const gradientIsCssImage = /gradient\(/i.test(cardGradient);

            // Reset shorthand so layered backgrounds don't get wiped.
            mediaEl.style.background = 'none';
            mediaEl.style.backgroundColor = gradientIsCssImage ? 'transparent' : cardGradient;

            if (cardImage) {
                // Keep color/gradient under the logo (logo alone was replacing the color).
                mediaEl.style.backgroundImage = gradientIsCssImage
                    ? `url("${cardImage}"), ${cardGradient}`
                    : `url("${cardImage}")`;

                if (project.cardImageMode === 'contain') {
                    const percent = Math.round(cardImageScale * 100);
                    mediaEl.style.backgroundSize = gradientIsCssImage
                        ? `auto ${percent}%, auto`
                        : `auto ${percent}%`;
                } else {
                    mediaEl.style.backgroundSize = gradientIsCssImage ? 'cover, cover' : 'cover';
                }

                mediaEl.style.backgroundPosition = gradientIsCssImage ? 'center, center' : 'center';
                mediaEl.style.backgroundRepeat = gradientIsCssImage ? 'no-repeat, no-repeat' : 'no-repeat';
            } else if (gradientIsCssImage) {
                mediaEl.style.backgroundImage = cardGradient;
                mediaEl.style.backgroundSize = 'auto';
                mediaEl.style.backgroundPosition = 'center';
                mediaEl.style.backgroundRepeat = 'no-repeat';
            } else {
                mediaEl.style.backgroundImage = 'none';
            }

            const bodyEl = document.createElement('div');
            bodyEl.className = 'work-body';

            const titleEl = document.createElement('h3');
            titleEl.className = 'work-title';
            titleEl.textContent = project.title || 'Project Name';

            const descEl = document.createElement('p');
            descEl.className = 'work-desc';
            descEl.textContent = project.desc || 'Project description';

            const yearEl = document.createElement('p');
            yearEl.className = 'work-date';
            yearEl.textContent = project.year || 'Year';

            const buttonEl = document.createElement('button');
            buttonEl.className = 'work-link';
            buttonEl.type = 'button';
            buttonEl.setAttribute('data-work-modal-trigger', '');
            buttonEl.innerHTML = 'View Details <span aria-hidden="true">›</span>';

            bodyEl.append(titleEl, descEl, yearEl, buttonEl);
            card.append(mediaEl, bodyEl);
            workGrid.appendChild(card);
        });

    }

    function initWorkModal() {
        const modal = document.getElementById('work-modal');
        if (!modal) return;

        const dialog = modal.querySelector('.work-modal__dialog');
        const backdrop = modal.querySelector('.work-modal__backdrop');
        const closeButton = modal.querySelector('.work-modal__close');
        const closeTargets = modal.querySelectorAll('[data-work-modal-close]');
        const triggers = document.querySelectorAll('[data-work-modal-trigger]');
        const titleEl = document.getElementById('work-modal-title');
        const descEl = document.getElementById('work-modal-desc');
        const projectYearEl = document.getElementById('work-modal-year');
        const roleEl = document.getElementById('work-modal-role');
        const toolsEl = document.getElementById('work-modal-tools');
        const linkEl = document.getElementById('work-modal-link');
        const mediaEl = document.getElementById('work-modal-media');
        const animatedParts = modal.querySelectorAll(
            '.work-modal__media, .work-modal__year, .work-modal__title, .work-modal__desc, .work-modal__meta-item'
        );
        const focusableSelector = 'button, [href], input, select, textarea, [tabindex]:not([tabindex="-1"])';
        let lastFocused = null;
        let isAnimating = false;

        const gallery = {
            images: [],
            index: 0,
            imgEl: null,
            prevEl: null,
            nextEl: null,
            countEl: null,
        };

        const lightbox = {
            root: null,
            imgEl: null,
            prevEl: null,
            nextEl: null,
            countEl: null,
            closeEl: null,
            isOpen: false,
        };

        const ensureLightboxShell = () => {
            if (lightbox.root) return;

            const root = document.createElement('div');
            root.className = 'work-lightbox';
            root.setAttribute('aria-hidden', 'true');

            const backdropEl = document.createElement('div');
            backdropEl.className = 'work-lightbox__backdrop';

            const dialogEl = document.createElement('div');
            dialogEl.className = 'work-lightbox__dialog';
            dialogEl.setAttribute('role', 'dialog');
            dialogEl.setAttribute('aria-modal', 'true');
            dialogEl.setAttribute('aria-label', 'Image viewer');

            const imgEl = document.createElement('img');
            imgEl.className = 'work-lightbox__img';
            imgEl.loading = 'eager';
            imgEl.decoding = 'async';
            imgEl.alt = '';

            const prev = document.createElement('button');
            prev.type = 'button';
            prev.className = 'work-lightbox__nav work-lightbox__nav--prev';
            prev.setAttribute('aria-label', 'Previous image');
            prev.innerHTML = '<svg viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M10 3 5 8l5 5" /></svg>';

            const next = document.createElement('button');
            next.type = 'button';
            next.className = 'work-lightbox__nav work-lightbox__nav--next';
            next.setAttribute('aria-label', 'Next image');
            next.innerHTML = '<svg viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M6 3l5 5-5 5" /></svg>';

            const count = document.createElement('div');
            count.className = 'work-lightbox__count';

            const close = document.createElement('button');
            close.type = 'button';
            close.className = 'work-lightbox__close';
            close.setAttribute('aria-label', 'Close image viewer');
            close.innerHTML = '<svg viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" aria-hidden="true"><path d="M4 4l8 8M12 4l-8 8" /></svg>';

            const closeLightbox = () => {
                if (!lightbox.isOpen) return;
                lightbox.isOpen = false;
                root.classList.remove('is-open');
                root.setAttribute('aria-hidden', 'true');
            };

            const syncLightbox = () => {
                if (!gallery.images.length) return;
                const length = gallery.images.length;
                const src = gallery.images[gallery.index];
                imgEl.src = src;
                imgEl.alt = `${titleEl.textContent} image ${gallery.index + 1} of ${length}`;
                count.textContent = `${gallery.index + 1} / ${length}`;
                const showNav = length > 1;
                prev.hidden = !showNav;
                next.hidden = !showNav;
            };

            prev.addEventListener('click', () => {
                setGalleryIndex(gallery.index - 1);
                syncLightbox();
            });
            next.addEventListener('click', () => {
                setGalleryIndex(gallery.index + 1);
                syncLightbox();
            });
            close.addEventListener('click', closeLightbox);
            backdropEl.addEventListener('click', closeLightbox);

            dialogEl.append(imgEl, prev, next, count, close);
            root.append(backdropEl, dialogEl);
            document.body.appendChild(root);

            lightbox.root = root;
            lightbox.imgEl = imgEl;
            lightbox.prevEl = prev;
            lightbox.nextEl = next;
            lightbox.countEl = count;
            lightbox.closeEl = close;

            lightbox.open = () => {
                if (!gallery.images.length) return;
                syncLightbox();
                lightbox.isOpen = true;
                root.classList.add('is-open');
                root.setAttribute('aria-hidden', 'false');
                window.requestAnimationFrame(() => close.focus());
            };

            lightbox.close = closeLightbox;
            lightbox.sync = syncLightbox;
        };

        const ensureGalleryShell = () => {
            if (gallery.imgEl) return;

            const img = document.createElement('img');
            img.className = 'work-modal__media-img';
            img.loading = 'lazy';
            img.decoding = 'async';
            img.alt = '';
            img.style.cursor = 'zoom-in';

            const prev = document.createElement('button');
            prev.type = 'button';
            prev.className = 'work-modal__nav work-modal__nav--prev';
            prev.setAttribute('aria-label', 'Previous image');
            prev.innerHTML = '<span aria-hidden="true">‹</span>';

            const next = document.createElement('button');
            next.type = 'button';
            next.className = 'work-modal__nav work-modal__nav--next';
            next.setAttribute('aria-label', 'Next image');
            next.innerHTML = '<span aria-hidden="true">›</span>';

            const count = document.createElement('div');
            count.className = 'work-modal__count';

            prev.addEventListener('click', () => setGalleryIndex(gallery.index - 1));
            next.addEventListener('click', () => setGalleryIndex(gallery.index + 1));
            img.addEventListener('click', () => {
                ensureLightboxShell();
                lightbox.open?.();
            });

            mediaEl.replaceChildren(img, prev, next, count);
            gallery.imgEl = img;
            gallery.prevEl = prev;
            gallery.nextEl = next;
            gallery.countEl = count;
        };

        const setGalleryIndex = (nextIndex) => {
            if (!gallery.images.length) return;

            const length = gallery.images.length;
            const wrapped = ((nextIndex % length) + length) % length;
            gallery.index = wrapped;

            const src = gallery.images[gallery.index];
            gallery.imgEl.src = src;
            gallery.imgEl.alt = `${titleEl.textContent} image ${gallery.index + 1} of ${length}`;
            gallery.countEl.textContent = `${gallery.index + 1} / ${length}`;

            const showNav = length > 1;
            gallery.prevEl.hidden = !showNav;
            gallery.nextEl.hidden = !showNav;
        };

        const setVisitLink = (href, label) => {
            const normalizedHref = href?.trim();
            const linkLabel = label?.trim() || 'Visit project';

            if (normalizedHref && normalizedHref !== '#') {
                linkEl.textContent = linkLabel;
                linkEl.href = normalizedHref;
                linkEl.target = '_blank';
                linkEl.rel = 'noopener noreferrer';
                linkEl.classList.remove('is-disabled');
                linkEl.removeAttribute('aria-disabled');
            } else {
                linkEl.textContent = 'Link available on request';
                linkEl.removeAttribute('href');
                linkEl.removeAttribute('target');
                linkEl.removeAttribute('rel');
                linkEl.classList.add('is-disabled');
                linkEl.setAttribute('aria-disabled', 'true');
            }
        };

        const populateModal = (card) => {
            const projectId = card.dataset.projectId;
            const project = WORK_PROJECTS[projectId] || {};

            titleEl.textContent = project.title || 'Project Name 1';
            descEl.textContent = project.desc || 'Project description';
            projectYearEl.textContent = project.year || '2026';
            roleEl.textContent = project.role || 'Details coming soon.';
            toolsEl.textContent = project.tools || 'Tools coming soon.';
            setVisitLink(project.link, project.linkLabel);

            const clearModalMedia = () => {
                gallery.images = [];
                gallery.index = 0;
                gallery.imgEl = null;
                gallery.prevEl = null;
                gallery.nextEl = null;
                gallery.countEl = null;
                mediaEl.replaceChildren();
                mediaEl.classList.remove('has-image');
                mediaEl.classList.add('is-empty');
                mediaEl.setAttribute('aria-hidden', 'true');
                mediaEl.style.background = '';
            };

            const modalImageList = Array.isArray(project.modalImages)
                ? project.modalImages.map((src) => String(src || '').trim()).filter(Boolean)
                : [];
            const fallbackImage = (project.fallbackImage || project.image || '').trim();
            const singleModalImage = (project.modalImage || fallbackImage).trim();
            const imagesToShow = modalImageList.length
                ? modalImageList
                : (singleModalImage ? [singleModalImage] : []);

            if (imagesToShow.length) {
                ensureGalleryShell();
                mediaEl.classList.add('has-image');
                mediaEl.classList.remove('is-empty');
                mediaEl.setAttribute('aria-hidden', 'false');
                gallery.images = imagesToShow;
                setGalleryIndex(0);
                return;
            }

            clearModalMedia();
        };

        const firstProjectCard = document.querySelector('.work-card[data-project-id]');
        if (firstProjectCard) {
            populateModal(firstProjectCard);
        }

        const resetAnimatedStyles = () => {
            gsap.set([backdrop, dialog, ...animatedParts], { clearProps: 'opacity,transform' });
        };

        const completeClose = () => {
            modal.classList.remove('is-open');
            modal.setAttribute('aria-hidden', 'true');
            document.body.classList.remove('modal-open');
            isAnimating = false;

            if (lastFocused instanceof HTMLElement) {
                lastFocused.focus();
            }
        };

        const closeModal = () => {
            if (!modal.classList.contains('is-open')) return;

            gsap.killTweensOf([backdrop, dialog, ...animatedParts]);

            isAnimating = true;
            gsap.timeline({
                defaults: { ease: 'power2.inOut' },
                onComplete: () => {
                    resetAnimatedStyles();
                    completeClose();
                },
            })
            .to(animatedParts, {
                opacity: 0,
                y: 18,
                duration: 0.24,
                stagger: 0.028,
            }, 0)
            .to(dialog, {
                opacity: 0,
                y: 30,
                scale: 0.965,
                duration: 0.32,
            }, 0.02)
            .to(backdrop, {
                opacity: 0,
                duration: 0.28,
            }, 0.04);
        };

        const trapFocus = (event) => {
            if (!modal.classList.contains('is-open') || event.key !== 'Tab') return;

            const focusables = [...dialog.querySelectorAll(focusableSelector)].filter(
                (el) => !el.hasAttribute('disabled') && !el.classList.contains('is-disabled')
            );

            if (focusables.length === 0) return;

            const first = focusables[0];
            const last = focusables[focusables.length - 1];

            if (event.shiftKey && document.activeElement === first) {
                event.preventDefault();
                last.focus();
            } else if (!event.shiftKey && document.activeElement === last) {
                event.preventDefault();
                first.focus();
            }
        };

        const openModal = (card, trigger) => {
            populateModal(card);
            lastFocused = trigger;
            modal.classList.add('is-open');
            modal.setAttribute('aria-hidden', 'false');
            document.body.classList.add('modal-open');

            gsap.killTweensOf([backdrop, dialog, ...animatedParts]);

            isAnimating = true;
            gsap.set(backdrop, { opacity: 0 });
            gsap.set(dialog, { opacity: 0, y: 40, scale: 0.95 });
            gsap.set(animatedParts, { opacity: 0, y: 26 });

            gsap.timeline({
                defaults: { ease: 'power3.out' },
                onComplete: () => {
                    isAnimating = false;
                    window.requestAnimationFrame(() => closeButton?.focus());
                },
            })
            .to(backdrop, {
                opacity: 1,
                duration: 0.3,
            }, 0)
            .to(dialog, {
                opacity: 1,
                y: 0,
                scale: 1,
                duration: 0.44,
            }, 0.04)
            .to(animatedParts, {
                opacity: 1,
                y: 0,
                duration: 0.34,
                stagger: 0.05,
            }, 0.18);
        };

        triggers.forEach((trigger) => {
            trigger.addEventListener('click', () => {
                const card = trigger.closest('.work-card');
                if (!card) return;
                openModal(card, trigger);
            });
        });

        closeTargets.forEach((target) => {
            target.addEventListener('click', closeModal);
        });

        document.addEventListener('keydown', (event) => {
            if (event.key === 'Escape') {
                if (lightbox.isOpen) {
                    lightbox.close?.();
                } else {
                    closeModal();
                }
            }

            if (modal.classList.contains('is-open') && gallery.images.length > 1) {
                if (event.key === 'ArrowLeft') setGalleryIndex(gallery.index - 1);
                if (event.key === 'ArrowRight') setGalleryIndex(gallery.index + 1);
                if (lightbox.isOpen) {
                    lightbox.sync?.();
                }
            }

            trapFocus(event);
        });
    }

    const snapToTopbar = () => {
        stopIntroViewportWatch();
        unlockIntroScroll();
        gsap.set(colorPanels, { display: 'none' });
        gsap.set(header, { height: headerHeight });
        gsap.set(headerBg, {
            height: headerHeight,
            width: '100vw',
            background: '#000000',
            borderBottom: 'none',
            zIndex: 6,
        });
        gsap.set(logo, {
            opacity: 1,
            width: logoSize,
            height: logoSize,
            top: '50%',
            left: barInset,
            xPercent: 0,
            yPercent: -50,
        });
        gsap.set(navLinks, { opacity: 1, right: statusInset });
        gsap.set(mainContent, { display: 'block', opacity: 1 });
        gsap.set('.fade-up', { opacity: 1, y: 0 });
        document.body.style.overflow = 'auto';
        document.body.style.overflowX = 'hidden';
        initScrollAnimations();
    };

    mainContent.style.display = 'block';
    hydrateWorkCardsFromMap();
    initCursorBloom();
    initWorkModal();
    lockIntroScroll();

    const silentCompleteIntro = () => {
        if (introFinished) {
            return;
        }
        introFinished = true;
        restoreTicker();
        introTl?.kill();
        introTl = null;
        window.portfolioLoader?.remove();
        snapToTopbar();
        markIntroPlayed();
    };

    if (!introEnabled || shouldSkipIntro()) {
        window.portfolioLoader?.remove();
        snapToTopbar();
        introFinished = true;
    } else {
        introTl = gsap.timeline({
            paused: true,
            onComplete: finishIntro,
        });

        gsap.set(logo, {
            left: '50%',
            top: '50%',
            xPercent: -50,
            yPercent: -50,
        });

        if (introVariant === 'original') {
            introTl.to(logo, {
                opacity: 1,
                duration: 1.5,
                ease: "power2.inOut",
                delay: 0.2
            })
            .to(logo, {
                opacity: 0.3,
                duration: 1.2,
                yoyo: true,
                repeat: 1,
                ease: "power1.inOut"
            });

            if (!isMobile) {
                introTl.to(headerBg, {
                    width: '40vw',
                    duration: 0.8,
                    ease: "expo.inOut"
                }, "+=0.2")
                .to(logo, {
                    left: '20vw',
                    duration: 0.8,
                    ease: "expo.inOut"
                }, "<")
                .to('.c1', { left: '40vw', duration: 0.25, ease: "power2.out" })
                .set('.c2', { left: '40vw' })
                .to('.c2', { left: '55vw', duration: 0.25, ease: "power2.out" })
                .set('.c3', { left: '55vw' })
                .to('.c3', { left: '70vw', duration: 0.25, ease: "power2.out" })
                .set('.c4', { left: '70vw' })
                .to('.c4', { left: '85vw', duration: 0.25, ease: "power2.out" })
                .set(headerBg, { zIndex: 6 }, "+=0.4")
                .to(headerBg, {
                    width: '100vw',
                    duration: 1.2,
                    ease: "power3.inOut"
                }, "<")
                .to(logo, {
                    left: '50vw',
                    duration: 1.2,
                    ease: "power3.inOut"
                }, "<");
            }

            introTl.set(colorPanels, { display: "none" }, isMobile ? "+=0.2" : "+=1.0");
        } else if (chipIntroSimplified) {
            // Simplified intro (mobile always, desktop under reduced motion):
            // the chip spins in the loader and fades out, the logo fades in and
            // holds for a beat, then the normal intro animation continues from
            // the logo stage. The colour-panel panorama is skipped.
            introTl.set(colorPanels, { display: 'none' })
            .set(headerBg, { width: '100vw' })
            .to(logo, {
                opacity: 1,
                duration: 1.5,
                ease: 'power2.inOut'
            })
            // Hold on the logo for a beat before it moves up into the header.
            .to({}, { duration: 2 });
        } else {
            introTl.set(headerBg, { width: 0 })
            .set(colorPanels, { left: '100vw', width: '100vw' })
            .to(colorPanels, {
                left: '-100vw',
                duration: 1.8,
                stagger: 0.22,
                ease: 'power2.inOut'
            })
            .set(colorPanels, { display: 'none' })
            .set(headerBg, { width: '100vw' })
            .to(logo, {
                opacity: 1,
                duration: 1.5,
                ease: 'power2.inOut'
            })
            .to({}, { duration: 0.6 })
            .set(colorPanels, { display: "none" });
        }

        // The simplified intro holds on the logo for the whole pause, then starts
        // the header morph; the full panorama intro overlaps the pause instead.
        introTl.to(header, {
            height: headerHeight,
            duration: 1.2,
            ease: "power3.inOut"
        }, chipIntroSimplified ? ">" : "<")
        .to(headerBg, {
            height: headerHeight,
            background: '#000000',
            backdropFilter: 'none',
            borderBottom: 'none',
            duration: 1.2,
            ease: "power3.inOut"
        }, "<")
        .to(logo, {
            width: logoSize,
            height: logoSize,
            top: '50%',
            left: barInset,
            xPercent: 0,
            yPercent: -50,
            duration: 1.2,
            ease: "power3.inOut"
        }, "<")
        .to(navLinks, {
            right: statusInset,
            duration: 1.2,
            ease: "power3.inOut"
        }, "<")

        // Step 6: Fade in status & main content
        .to(navLinks, {
            opacity: 1,
            duration: 0.6,
            ease: "power2.out"
        }, "-=0.2")
        .to(mainContent, {
            opacity: 1,
            duration: 0.8,
            ease: "power2.out"
        }, "-=0.4");

        if (document.hidden) {
            silentCompleteIntro();
        } else if (introVariant === 'chips') {
            const loaderReady = window.portfolioLoader?.ready || Promise.resolve();
            loaderReady.then(() => new Promise((resolve) => window.setTimeout(resolve, 3000)))
                .then(() => window.portfolioLoader?.leave())
                .then(() => {
                    if (!introFinished) introTl.play();
                });
        } else {
            introTl.play();
        }

        document.addEventListener('visibilitychange', () => {
            if (introFinished) {
                return;
            }
            if (document.hidden) {
                silentCompleteIntro();
            }
        });

        window.addEventListener('pagehide', silentCompleteIntro);
        window.addEventListener('pageshow', (event) => {
            if (event.persisted && !introFinished) {
                silentCompleteIntro();
            }
        });
    }

    const yearEl = document.getElementById('year');
    if (yearEl) yearEl.textContent = new Date().getFullYear();

    // Dynamic intro panel colors
    const colorPalettes = [
        [
            'oklch(0.72 0.18 245)',
            'oklch(0.70 0.19 285)',
            'oklch(0.75 0.16 325)',
            'oklch(0.68 0.20 35)'
        ],
        [
            'oklch(0.76 0.16 165)',
            'oklch(0.71 0.19 195)',
            'oklch(0.73 0.17 255)',
            'oklch(0.78 0.14 310)'
        ],
        [
            'oklch(0.69 0.21 295)',
            'oklch(0.74 0.18 330)',
            'oklch(0.71 0.20 15)',
            'oklch(0.72 0.15 210)'
        ],
        [
            'oklch(0.79 0.17 28)',
            'oklch(0.73 0.19 65)',
            'oklch(0.67 0.18 185)',
            'oklch(0.75 0.16 270)'
        ]
    ];

    let currentPaletteIndex = 0;

    function updateAccentColors(paletteIndex) {
        const palette = colorPalettes[paletteIndex % colorPalettes.length];
        const root = document.documentElement;

        root.style.setProperty('--c1', palette[0]);
        root.style.setProperty('--c2', palette[1]);
        root.style.setProperty('--c3', palette[2]);
        root.style.setProperty('--c4', palette[3]);
    }

    function getRandomInterval() {
        return (2 + Math.random() * 2) * 60 * 1000;
    }

    function startColorCycler() {
        const STORAGE_KEY = 'portfolioColorPaletteIndex';
        const savedIndex = localStorage.getItem(STORAGE_KEY);

        if (savedIndex !== null) {
            currentPaletteIndex = parseInt(savedIndex, 10);
        } else {
            currentPaletteIndex = Math.floor(Math.random() * colorPalettes.length);
        }

        updateAccentColors(currentPaletteIndex);

        const cycleColors = () => {
            currentPaletteIndex = (currentPaletteIndex + 1) % colorPalettes.length;
            updateAccentColors(currentPaletteIndex);
            localStorage.setItem(STORAGE_KEY, currentPaletteIndex.toString());
            setTimeout(cycleColors, getRandomInterval());
        };

        setTimeout(cycleColors, getRandomInterval());
    }

    startColorCycler();
});
