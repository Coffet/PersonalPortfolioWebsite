# Maintenance mode on the Linode box

Nginx is the public door; Java only listens on `127.0.0.1:8080`. Whether visitors
get the app or a static page is decided by the location snippet that the site
config includes:

```
/etc/nginx/sites-available/portfolio
└── include /etc/nginx/snippets/portfolio-location.conf   (a symlink)
        ├── portfolio-proxy.conf      -> Java app          (mode: app)
        ├── portfolio-forefront.conf  -> /var/www/forefront (mode: forefront)
        └── portfolio-unpaid.conf     -> /var/www/unpaid    (mode: unpaid)
```

`portfolio-site-mode` rewrites the symlink, runs `nginx -t`, reloads, and rolls
the symlink back if either step fails. No request is dropped when the app is
already down.

## The two lines you asked about

```bash
sudo portfolio-site-mode forefront   # maintenance page on, app can be stopped
sudo portfolio-site-mode app         # back to the Java app
```

```bash
sudo systemctl stop portfolio.service     # stop the app (maintenance window)
sudo systemctl start portfolio.service    # start it again
```

`unpaid` is the same switch with the "Off for now" copy instead of
"Back in a moment".

## Java runtime (patched for Java4Shell)

The box runs the patched **Amazon Corretto 17.0.21.1.2** (`17.0.21.1+2-LTS`),
installed under `/usr/lib/jvm/java-17-amazon-corretto`. `/usr/bin/java` is an
`update-alternatives` link to that build (manual mode, priority 3000). Ubuntu's
`openjdk-17-jre-headless` package is still installed for rollback, but it is the
Java4Shell-affected `17.0.21.0.3` build and must not be selected.

CVE-2026-114938 ("Java4Shell") is fixed in OpenJDK `17.0.21.1` (also
`21.0.13.1`, `25.0.5.1`, `27.0.1.1`). When the runtime was patched on
2026-11-18, Ubuntu's archive still only offered `17.0.21.0.3`, and its Java 21
and Java 25 packages were affected builds too, so the patched Corretto package
was installed instead. The interim `-XX:-UseBASE64Intrinsics` mitigation from
[BellSoft's guidance](https://bell-sw.com/blog/addressing-java4shell-in-liberica-jdk/)
was used while that was set up and then removed once the fixed build was
verified. `deploy/bootstrap-server.sh` installs the patched build directly, so
a freshly bootstrapped box does not need the flag either.

Check the live runtime:

```bash
java -version                 # expect 17.0.21.1 (build 17.0.21.1+2-LTS)
readlink -f /usr/bin/java     # /usr/lib/jvm/java-17-amazon-corretto/bin/java
```

## nginx (patched for nginx2root)

The box runs Ubuntu's nginx **`1.24.0-2ubuntu7.20`** (package version), the
security level from [USN-9159-1](https://ubuntu.com/security/notices/USN-9159-1)
(2026-11-19). That update fixed the HTTP/2 "nginx2root" / "nginx2shell" remote
code execution bugs (CVE-2026-123007, CVE-2026-123633) plus CVE-2026-118899,
CVE-2026-123634 and CVE-2026-113425. Upstream fixed them in nginx 1.30.7 /
1.31.9; Ubuntu backports to the 1.24.0 package, so **`nginx -v` still prints
`nginx/1.24.0`** — compare the package version (`dpkg-query`) with the USN, not
the version string.

HTTP/2 is deliberately **not enabled** here (`listen 443 ssl;` only, no
`http2 on;`), so the two HTTP/2 RCE paths are not reachable; the origin only
negotiates `http/1.1`. Keep it that way unless you intentionally need HTTP/2.
Check:

```bash
dpkg-query -W -f='${Version}\n' nginx        # expect 1.24.0-2ubuntu7.20 or later
nginx -T 2>/dev/null | grep -E 'listen.*http2|^[[:space:]]*http2[[:space:]]' || echo "HTTP/2 off"
openssl s_client -connect coft.moe:443 -servername coft.moe -alpn h2 </dev/null 2>&1 \
  | grep -E 'ALPN protocol|No ALPN negotiated'   # from outside: expect "No ALPN negotiated"
```

### Updating nginx

```bash
sudo cp -a /etc/nginx "/root/nginx-config-$(date -u +%Y%m%dT%H%M%SZ)"
sudo apt-get update
sudo apt-get install --only-upgrade nginx nginx-common
dpkg-query -W -f='${Version}\n' nginx
sudo nginx -t && sudo systemctl restart nginx   # restart, not reload: the running binary must be replaced
curl -sI https://coft.moe/ | head -1            # expect 200
```

The restart drops in-flight connections (expect a sub-second blip). A `reload`
alone does **not** pick up the new binary. If `/etc/nginx` has local edits,
pass `-o Dpkg::Options::=--force-confold` to apt so the conffiles are kept.

## Planned maintenance (sequence)

```bash
# 1. Put the static page up first, so the site never shows a Cloudflare error.
sudo portfolio-site-mode forefront

# 2. Do the work (Java update, WAR swap, reboot, ...). Stop the app first only
#    if the work touches it.
sudo systemctl stop portfolio.service
# ...
sudo systemctl start portfolio.service
curl -fsS http://127.0.0.1:8080/ >/dev/null && echo app-is-up

# 3. Put the proxy back.
sudo portfolio-site-mode app
```

### Updating the Java runtime

Corretto 17 packages are listed on the
[Corretto 17 releases page](https://github.com/corretto/corretto-17/releases)
(the `.deb` link and its MD5 are in the release notes). Take the maintenance
page up first, then:

```bash
sudo portfolio-site-mode forefront
sudo systemctl stop portfolio.service
# Replace <version> with the patched build, e.g. 17.0.21.1.2
curl -fLO "https://corretto.aws/downloads/resources/<version>/java-17-amazon-corretto-jdk_<version>-1_amd64.deb"
echo "<md5 from the release notes>  java-17-amazon-corretto-jdk_<version>-1_amd64.deb" | md5sum -c -
sudo dpkg -i java-17-amazon-corretto-jdk_<version>-1_amd64.deb
java -version
sudo systemctl start portfolio.service
curl -fsS http://127.0.0.1:8080/ >/dev/null && echo app-is-up
sudo portfolio-site-mode app
```

No unit edit is needed: `/usr/bin/java` keeps pointing at the Corretto
alternative (priority 3000), and the JVM must be restarted for a new runtime to
take effect. Ubuntu's `openjdk-17-jre-headless` still receives security updates
through unattended-upgrades, but it is not the default runtime.

Once Ubuntu ships `17.0.21.1` or later, you can return to the distro package:

```bash
sudo apt-get update && sudo apt-get install --only-upgrade openjdk-17-jre-headless
java -version                                        # expect 17.0.21.1+
sudo update-alternatives --set java /usr/lib/jvm/java-17-openjdk-amd64/bin/java
sudo systemctl restart portfolio.service
```

If you switch to an Ubuntu build older than `17.0.21.1`, put
`-XX:-UseBASE64Intrinsics` back on `ExecStart` in
`/etc/systemd/system/portfolio.service` and run `systemctl daemon-reload` —
[BellSoft](https://bell-sw.com/blog/addressing-java4shell-in-liberica-jdk/)
documents the flag as the interim mitigation.

For a WAR swap there is no need to stop the unit by hand:

```bash
scp target/portfolio.war root@SERVER:/home/deploy/portfolio-app/portfolio.war.new
ssh root@SERVER 'bash /home/deploy/remote-release.sh'
```

`remote-release.sh` keeps `portfolio.war.bak`, restarts the unit, polls
`127.0.0.1:8080` for up to 60 s, and rolls the previous WAR back if the new one
never answers. Run it while the forefront page is up so visitors never see the
restart.

## Verify from outside

```bash
curl -sI https://coft.moe/ | head -1                     # expect 200
ssh root@SERVER 'bash /tmp/ppw/probe.sh whatever'        # prints which page is live
```

The page markers are `Back in a moment` (forefront) and `Off for now` (unpaid);
the Java app has neither.

## When the box itself is gone (suspended / powered off)

Nothing on the server can help — a suspended Linode has no running nginx.
Cloudflare still answers for the domain, so the notice has to come from there:
`deploy/cloudflare/unpaid-fallback-worker.js` proxies to the origin and answers
with the "Off for now" page when the origin times out, returns 5xx, **or** when
the Linode account has an overdue open invoice (set `LINODE_TOKEN` to enable
that check). Deploy instructions are in the file header.

Until that Worker is deployed, an origin that is up but whose app is dead can
still be covered by `deploy/forefront/nginx-notice.conf` (flag file
`/etc/portfolio-down` + `error_page 502 503 504 =503 /notice.html`).

## Gotchas

- The notice pages (`deploy/forefront/index.html`, `unpaid.html`, and the copy
  inside `deploy/cloudflare/unpaid-fallback-worker.js`) load Instrument Sans
  from Google Fonts, so their CSP needs `https://fonts.googleapis.com` in
  `style-src` and `https://fonts.gstatic.com` in `font-src`. The app-level CSP
  in `nginx-security-headers.conf` already allows both; `portfolio-forefront.conf`
  and `portfolio-unpaid.conf` declare their own headers and carry the same
  allowances. If a font request is blocked the page still renders — it just falls
  back to Segoe UI / the system sans.
- Held pages are served with `Last-Modified`/`ETag` but no `Cache-Control`, so a
  browser can keep showing the previous page after a mode switch. Hard-refresh
  (Ctrl+Shift+R / Cmd+Shift+R) or load `https://coft.moe/?v=2` to check the
  origin before assuming the switch failed.
- `/etc/portfolio.env` does not exist on the live box: its unit carries five
  `Environment=` lines instead (forwarded-header strategy, session-cookie flags,
  CMS seed owner). `deploy/portfolio.service` reads `/etc/portfolio.env` and
  would drop those settings if installed over the live unit — back up
  `/etc/systemd/system/portfolio.service` first and merge, don't overwrite.
- `nginx -t` + `reload` is not instantaneous: a request issued in the same
  second can still hit an old worker. Probe twice before believing a result.
- Never run `sed -i` over `/etc/nginx/snippets/portfolio-*.conf`: the glob
  includes the `portfolio-location.conf` symlink and `sed -i` replaces it with a
  regular file, which trips the mode script's symlink check. Re-create it with
  `ln -sfn /etc/nginx/snippets/portfolio-proxy.conf /etc/nginx/snippets/portfolio-location.conf`.
- These scripts ship with LF endings (see `.gitattributes`); a CRLF checkout
  breaks the shebang when copied to Ubuntu.
