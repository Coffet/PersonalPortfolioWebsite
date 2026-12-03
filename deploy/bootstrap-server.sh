#!/bin/bash
# One-time Linode setup. Run as root from a checkout of this repo:
#   sudo bash deploy/bootstrap-server.sh
# After this, GitHub Actions copies only portfolio.war. It does not git-pull source.
set -euo pipefail

if [ "$(id -u)" -ne 0 ]; then
  echo "Run as root: sudo bash deploy/bootstrap-server.sh"
  exit 1
fi

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
APP_DIR="/home/deploy/portfolio-app"

export DEBIAN_FRONTEND=noninteractive
apt-get update -y
apt-get install -y java-common nginx curl ufw openssl

# Java 17 runtime. Ubuntu's archive still ships the Java4Shell-affected
# 17.0.21.0.3 build (CVE-2026-114938), so install the patched Amazon Corretto
# package instead of openjdk-17-jre-headless. Bump CORRETTO_VERSION and
# CORRETTO_MD5 together; the MD5 is published in the Corretto release notes.
CORRETTO_VERSION="17.0.21.1.2"
CORRETTO_MD5="192bda158cf2d85ae9e8f0bb138f3f34"
CORRETTO_DEB="java-17-amazon-corretto-jdk_${CORRETTO_VERSION}-1_amd64.deb"
if [ "$(uname -m)" != "x86_64" ]; then
  echo "This bootstrap installs an amd64 Corretto build; for $(uname -m), install a patched Java 17 manually and point /usr/bin/java at it." >&2
  exit 1
fi
curl -fsSL -o "/tmp/$CORRETTO_DEB" \
  "https://corretto.aws/downloads/resources/${CORRETTO_VERSION}/${CORRETTO_DEB}"
echo "${CORRETTO_MD5}  /tmp/${CORRETTO_DEB}" | md5sum -c -
dpkg -i "/tmp/$CORRETTO_DEB"
rm -f "/tmp/$CORRETTO_DEB"
java -version

id deploy >/dev/null 2>&1 || useradd --create-home --shell /bin/bash deploy

mkdir -p \
  "$APP_DIR/storage/database" \
  "$APP_DIR/storage/uploads/projects" \
  "$APP_DIR/storage/uploads/gallery" \
  "$APP_DIR/storage/uploads/blog" \
  /home/deploy/.ssh \
  /etc/nginx/snippets \
  /var/www/forefront \
  /var/www/unpaid \
  /etc/ssl/cf

chmod 700 /home/deploy/.ssh
touch /home/deploy/.ssh/authorized_keys
chmod 600 /home/deploy/.ssh/authorized_keys

if [ ! -f /etc/ssl/cf/coft.moe.pem ]; then
  openssl req -x509 -nodes -days 825 -newkey rsa:2048 \
    -keyout /etc/ssl/cf/coft.moe.key \
    -out /etc/ssl/cf/coft.moe.pem \
    -subj "/CN=coft.moe"
  chmod 600 /etc/ssl/cf/coft.moe.key
fi

install -m 644 "$SCRIPT_DIR/nginx-security-headers.conf" /etc/nginx/snippets/nginx-security-headers.conf
install -m 644 "$SCRIPT_DIR/nginx-portfolio-proxy.conf" /etc/nginx/snippets/portfolio-proxy.conf
install -m 644 "$SCRIPT_DIR/nginx-portfolio-forefront.conf" /etc/nginx/snippets/portfolio-forefront.conf
install -m 644 "$SCRIPT_DIR/nginx-portfolio-unpaid.conf" /etc/nginx/snippets/portfolio-unpaid.conf
ln -sfn /etc/nginx/snippets/portfolio-proxy.conf /etc/nginx/snippets/portfolio-location.conf
install -m 755 "$SCRIPT_DIR/set-nginx-mode.sh" /usr/local/sbin/portfolio-site-mode
install -m 644 "$SCRIPT_DIR/nginx-site.example.conf" /etc/nginx/sites-available/portfolio
install -m 644 "$SCRIPT_DIR/portfolio.service" /etc/systemd/system/portfolio.service
install -m 440 "$SCRIPT_DIR/sudoers-deploy" /etc/sudoers.d/portfolio-deploy
cp -a "$SCRIPT_DIR/forefront/." /var/www/forefront/
chown -R root:root /var/www/forefront
chmod -R a+rX /var/www/forefront
install -m 644 "$SCRIPT_DIR/forefront/unpaid.html" /var/www/unpaid/index.html
install -m 644 "$SCRIPT_DIR/forefront/favicon.ico" /var/www/unpaid/favicon.ico
cp -a "$SCRIPT_DIR/forefront/assets" /var/www/unpaid/
chown -R root:root /var/www/unpaid
chmod -R a+rX /var/www/unpaid
visudo -c -f /etc/sudoers.d/portfolio-deploy

if [ ! -f /etc/portfolio.env ]; then
  install -m 600 "$SCRIPT_DIR/portfolio.env.example" /etc/portfolio.env
  echo "Edit /etc/portfolio.env and set CMS seed credentials before the first start."
fi

chown -R deploy:deploy /home/deploy
rm -f /etc/nginx/sites-enabled/default
ln -sfn /etc/nginx/sites-available/portfolio /etc/nginx/sites-enabled/portfolio
nginx -t

systemctl daemon-reload
systemctl enable nginx portfolio.service
systemctl reload nginx || systemctl start nginx

ufw allow OpenSSH
ufw allow 80/tcp
ufw allow 443/tcp
ufw --force enable

if [ ! -f /home/deploy/.ssh/github_actions_deploy.pub ]; then
  sudo -u deploy ssh-keygen -t ed25519 -N "" -C "github-actions-deploy" \
    -f /home/deploy/.ssh/github_actions_deploy
fi
PUB="$(cat /home/deploy/.ssh/github_actions_deploy.pub)"
grep -qxF "$PUB" /home/deploy/.ssh/authorized_keys || echo "$PUB" >> /home/deploy/.ssh/authorized_keys
chmod 600 /home/deploy/.ssh/authorized_keys
chown deploy:deploy /home/deploy/.ssh/authorized_keys

echo
echo "Bootstrap done. Add GitHub Actions secrets, then push to main:"
echo "  DEPLOY_HOST     this server IP"
echo "  DEPLOY_USER     deploy"
echo "  DEPLOY_SSH_KEY  output of: sudo cat /home/deploy/.ssh/github_actions_deploy"
echo
echo "First deploy starts Java when GitHub uploads portfolio.war."
echo "Until then, nginx is up but proxying to a process that is not running yet."
echo
echo "Optional S3-compatible storage:"
echo "  - External (AWS S3 / Cloudflare R2 / Backblaze B2): set PORTFOLIO_STORAGE_S3_* env vars."
echo "  - Local MinIO (127.0.0.1 only): sudo bash deploy/bootstrap-minio.sh"
echo "    then: sudo bash deploy/provision-minio-app.sh (bucket + scoped app user)."
echo "Do not ufw allow 9000. git push does not install MinIO or move uploads."
