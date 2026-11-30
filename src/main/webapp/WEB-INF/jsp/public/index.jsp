<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <%@ include file="/WEB-INF/jsp/layout/public-head.jspf" %>
    <link rel="preload" href="${ctx}/assets/images/logo.webp" as="image" type="image/webp">
    <style>
        .site-loader { position: fixed; inset: 0; z-index: 10000; display: grid; place-items: center; background: #000; transition: opacity .55s ease; }
        .site-loader.is-leaving { opacity: 0; pointer-events: none; }
        .site-loader__chip { position: absolute; width: min(34vw, 170px); aspect-ratio: .78; border-radius: 48% 45% 45% 48%; background: radial-gradient(ellipse at 30% 25%, #f6e5a0, #c8a556 65%, #8d6830); transform: rotate(-12deg); animation: chip-fallback .8s linear infinite; }
        .site-loader__gif { position: absolute; width: min(80vw, 90vh, 498px); height: auto; }
        .site-loader.has-gif .site-loader__chip { display: none; }
        .site-loader__status { position: absolute; width: 1px; height: 1px; overflow: hidden; clip-path: inset(50%); }
        @keyframes chip-fallback { to { transform: rotate(-12deg) rotateY(360deg); } }
        @media (min-width: 769px) { .site-loader__gif { width: min(80vw, 90vh, 250px); } }
        @media (prefers-reduced-motion: reduce) { .site-loader__chip { animation: none; } }
    </style>
    <link rel="stylesheet" href="${ctx}/assets/css/style.css?v=21">
    <noscript><style>#site-loader { display: none; } body { overflow: auto; } #header, .header-bg { height: 75px; } .color-panel { display: none; } #logo { opacity: 1; width: 70px; height: 70px; left: 30px; transform: translate(0, -50%); } #nav-links, #main-content, .fade-up { opacity: 1; } #main-content { display: block; } .fade-up { transform: none; }</style></noscript>
</head>
<body class="${introEnabled ? '' : 'has-settled-header intro-fallback'}" data-intro-enabled="${introEnabled}" data-intro-variant="${introVariant}">
    <c:if test="${introEnabled and introVariant eq 'chips'}">
        <div class="site-loader" id="site-loader" role="status"><span class="site-loader__chip" aria-hidden="true"></span><span class="site-loader__status">Loading the portfolio</span></div>
        <script src="${ctx}/assets/js/site-loader.js?v=4"></script>
    </c:if>
    <%@ include file="/WEB-INF/jsp/layout/public-header.jspf" %>

    <main id="main-content">
        <section id="hero">
            <div class="hero-glows" aria-hidden="true">
                <div class="hero-glow hero-glow--left"></div>
                <div class="hero-glow hero-glow--center"></div>
                <div class="hero-glow hero-glow--right"></div>
            </div>
            <div class="wrap hero-copy fade-up">
                <h1>Hi, I'm Kenny.<br>Nice to meet you.</h1>
                <p class="hero-lede">
                    I design interfaces that feel human.<br>
                    Let's make something good.<br>
                    Together.
                </p>
            </div>
        </section>

        <section id="connect" class="section-block">
            <div class="wrap">
                <div class="connect-panel fade-up">
                    <h2 class="connect-title">Speaking is the best way of starting a friendship.<br>Or a path towards connection.</h2>
                    <p class="connect-kicker">Find me around the web</p>

                    <div class="social-grid">
                        <a class="social-card" href="https://github.com/Coffet" target="_blank" rel="noopener noreferrer">
                            <span class="social-icon" aria-hidden="true">
                                <svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 .297c-6.63 0-12 5.373-12 12 0 5.303 3.438 9.8 8.205 11.385.6.113.82-.258.82-.577 0-.285-.01-1.04-.015-2.04-3.338.724-4.042-1.61-4.042-1.61C4.422 18.07 3.633 17.7 3.633 17.7c-1.087-.744.084-.729.084-.729 1.205.084 1.838 1.236 1.838 1.236 1.07 1.835 2.809 1.305 3.495.998.108-.776.417-1.305.76-1.605-2.665-.3-5.466-1.332-5.466-5.93 0-1.31.465-2.38 1.235-3.22-.135-.303-.54-1.523.105-3.176 0 0 1.005-.322 3.3 1.23.96-.267 1.98-.399 3-.405 1.02.006 2.04.138 3 .405 2.28-1.552 3.285-1.23 3.285-1.23.645 1.653.24 2.873.12 3.176.765.84 1.23 1.91 1.23 3.22 0 4.61-2.805 5.625-5.475 5.92.42.36.81 1.096.81 2.22 0 1.606-.015 2.896-.015 3.286 0 .315.21.69.825.57C20.565 22.092 24 17.592 24 12.297c0-6.627-5.373-12-12-12"/></svg>
                            </span>
                            <span class="social-name">Github</span>
                            <span class="social-user">@Coffet</span>
                            <!-- <span class="social-visit">Visit <span aria-hidden="true">&gt;</span></span> -->
                        
                            <span class="social-visit">Visit <span aria-hidden="true">›</span> </span>

                        </a>

                        <a class="social-card" href="https://discordapp.com/users/971666916525621258" target="_blank" rel="noopener noreferrer">
                            <span class="social-icon" aria-hidden="true">
                                <svg viewBox="0 0 24 24" fill="currentColor"><path d="M19.27 5.33C17.94 4.71 16.5 4.26 15 4a.1.1 0 0 0-.07.03c-.18.33-.39.76-.53 1.09a16.1 16.1 0 0 0-4.8 0c-.14-.34-.36-.76-.54-1.09A.1.1 0 0 0 9 4c-1.5.26-2.94.71-4.27 1.33a.09.09 0 0 0-.04.03C2.43 9.05 1.73 12.65 2.09 16.2c0 .02.01.04.03.05 1.8 1.32 3.53 2.12 5.24 2.65a.1.1 0 0 0 .11-.04c.4-.55.76-1.13 1.07-1.74a.1.1 0 0 0-.05-.13 10.7 10.7 0 0 1-1.52-.73.1.1 0 0 1-.01-.16c.1-.08.21-.16.3-.24a.1.1 0 0 1 .1-.01c3.19 1.46 6.64 1.46 9.8 0a.1.1 0 0 1 .1.01c.1.08.2.16.3.24a.1.1 0 0 1 0 .16c-.49.28-.99.52-1.53.73a.1.1 0 0 0-.05.13c.32.61.68 1.19 1.07 1.74a.1.1 0 0 0 .11.04c1.72-.53 3.45-1.33 5.25-2.65a.1.1 0 0 0 .03-.05c.42-4.11-.7-7.68-2.98-10.84a.07.07 0 0 0-.03-.03zM8.52 14.41c-.96 0-1.75-.88-1.75-1.96s.77-1.96 1.75-1.96 1.77.88 1.75 1.96c0 1.08-.77 1.96-1.75 1.96zm6.97 0c-.96 0-1.75-.88-1.75-1.96s.77-1.96 1.75-1.96 1.77.88 1.75 1.96c0 1.08-.79 1.96-1.75 1.96z"/></svg>
                            </span>
                            <span class="social-name">Discord</span>
                            <span class="social-user">@thekccw</span>
<!-- <span class="social-visit">Visit <span aria-hidden="true">&gt;</span></span> -->
                        
                            <span class="social-visit">Visit <span aria-hidden="true">›</span> </span>                        </a>

                        <a class="social-card" href="https://x.com/coftdo" target="_blank" rel="noopener noreferrer">
                            <span class="social-icon" aria-hidden="true">
                                <svg viewBox="0 0 24 24" fill="currentColor"><path d="M18.244 2.25h3.308l-7.227 8.26 8.502 11.24H16.17l-4.714-6.231-5.401 6.231H2.744l7.727-8.835L1.254 2.25H8.08l4.253 5.622L18.244 2.25zm-1.161 17.52h1.833L7.084 4.126H5.117z"/></svg>
                            </span>
                            <span class="social-name">X</span>
                            <span class="social-user">@coftdo</span>
<!-- <span class="social-visit">Visit <span aria-hidden="true">&gt;</span></span> -->
                        
                            <span class="social-visit">Visit <span aria-hidden="true">›</span> </span>                        </a>

                        <a class="social-card" href="mailto:KennyCCW@protonmail.com">
                            <span class="social-icon" aria-hidden="true">
                                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="5" width="18" height="14" rx="2"/><path d="m4 7 8 6 8-6"/></svg>
                            </span>
                            <span class="social-name">Email</span>
                            <span class="social-user">KennyCCW@protonmail.com</span>
<!-- <span class="social-visit">Visit <span aria-hidden="true">&gt;</span></span> -->
                        
                            <span class="social-visit">Visit <span aria-hidden="true">›</span> </span>                        </a>
                    </div>
                </div>
            </div>
        </section>

        <section id="about" class="section-block">
            <div class="wrap">
                <div class="about-copy fade-up">
                    <p class="section-label">Who Am I?</p>
                    <h2 class="section-heading">A bit about me</h2>
                    <div class="about-body">
                        <p>I'm a Computer Science graduate focused on UI and UX. I care about making interfaces that feel human. Clean, calm, and a little bit thoughtful.</p>
                        <p>I like building things that don't get in the way. Whether it's a product, a small tool, or just a better way to say hello.</p>
                        <p>I hope we can have a great partnership in near future.</p>
                    </div>
                </div>
            </div>
        </section>

        <section id="work" class="section-block">
            <div class="wrap">
                <div class="work-intro fade-up">
                    <p class="section-label">Work Showcase</p>
                    <h2 class="section-heading">My Past Work</h2>
                    <p class="section-sub">My previous work, on personal or group.</p>
                </div>

                <div id="work-grid" class="work-grid fade-up">
                    <!-- Cards are rendered from SQLite-backed JSON embedded below -->
                </div>
            </div>
        </section>
    </main>

    <footer class="site-end">
        <div class="wrap footer-cta fade-up">
            <div class="footer-copy">
                <p class="footer-heading">Still building, Still listening.</p>
                <p class="footer-sub">If something resonates, say hello.</p>
                <a class="status-link footer-status" href="mailto:blaze459077@gmail.com">
                    <span class="status-dot" aria-hidden="true"></span>
                    <span class="status-text">Open to interesting conversations</span>
                </a>
            </div>
            <nav class="footer-nav" aria-label="Footer">
                <a href="${ctx}/">Index</a>
                <a href="https://github.com/Coffet" target="_blank" rel="noopener noreferrer">GitHub</a>
                <a href="${ctx}/blog">Blog</a>
                <a href="${ctx}/gallery">Gallery</a>
                <!-- <a href="${ctx}/cv.pdf">CV</a> -->
                <a href="${ctx}/Chow_Cheuk_Wai_CV_AcaCert.pdf">CV</a>

            </nav>
        </div>
        <div class="footer-rule"></div>
        <div class="wrap footer-bar">
            <div class="footer-bar-left">
                <span>Coft © <span id="year">2026</span></span>
                <span>Made with care</span>
                <span>Designed in Figma</span>
            </div>
            <span>Version 4</span>
        </div>
    </footer>

    <div class="work-modal" id="work-modal" aria-hidden="true">
        <div class="work-modal__backdrop" data-work-modal-close></div>
        <div class="work-modal__dialog" role="dialog" aria-modal="true" aria-labelledby="work-modal-title">
            <button class="work-modal__close" type="button" aria-label="Close project details" data-work-modal-close>
                <svg viewBox="0 0 16 16" aria-hidden="true">
                    <path d="M4 4L12 12M12 4L4 12" />
                </svg>
            </button>

            <div class="work-modal__media is-empty" id="work-modal-media" aria-hidden="true"></div>

            <div class="work-modal__content">
                <p class="work-modal__year" id="work-modal-year">--</p>
                <h3 class="work-modal__title" id="work-modal-title">Project details</h3>
                <p class="work-modal__desc" id="work-modal-desc">Loading project description...</p>

                <dl class="work-modal__meta">
                    <div class="work-modal__meta-item">
                        <dt>Role</dt>
                        <dd id="work-modal-role">Loading role details...</dd>
                    </div>
                    <div class="work-modal__meta-item">
                        <dt>Tools</dt>
                        <dd id="work-modal-tools">Loading tools...</dd>
                    </div>
                    <div class="work-modal__meta-item work-modal__meta-item--link">
                        <dt>Visit</dt>
                        <dd><a class="work-modal__visit is-disabled" id="work-modal-link" aria-disabled="true">Link available on request</a></dd>
                    </div>
                </dl>
            </div>
        </div>
    </div>

    <script id="work-projects-data" type="application/json"><c:out value="${workProjectsJson}" escapeXml="false" /></script>
    <script src="https://cdnjs.cloudflare.com/ajax/libs/gsap/3.12.5/gsap.min.js" defer></script>
    <script src="https://cdnjs.cloudflare.com/ajax/libs/gsap/3.12.5/ScrollTrigger.min.js" defer></script>
    <script src="${ctx}/assets/js/script.js?v=11" defer></script>
</body>
</html>
