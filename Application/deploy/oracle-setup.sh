#!/usr/bin/env bash
# One-command setup for an Oracle Cloud "Always Free" Ubuntu VM (also works on any Ubuntu server).
#
#   git clone https://github.com/dipesh2105/Globus-Medical-Employee-Management.git
#   cd Globus-Medical-Employee-Management/Application
#   bash deploy/oracle-setup.sh
#
# What it does (safe to re-run; existing settings in .env are kept):
#   1. Installs Docker Engine + Compose plugin if missing.
#   2. Opens ports 80/443 in the VM's own firewall (Oracle's Ubuntu images block them by default).
#   3. Creates .env with random secrets, a strong admin password and a free HTTPS domain
#      (<public-ip>.sslip.io) unless DOMAIN is given.
#   4. Builds and starts MySQL, the API, nginx and Caddy (automatic Let's Encrypt HTTPS).
#
# Optional overrides:  DOMAIN=my.domain.com ACME_EMAIL=me@example.com bash deploy/oracle-setup.sh
set -euo pipefail

APP_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$APP_DIR"
COMPOSE=(sudo docker compose -f docker-compose.yml -f docker-compose.prod.yml)

say() { printf '\n\033[1;36m==> %s\033[0m\n' "$*"; }

# --- 1. Docker -----------------------------------------------------------------------------
if ! command -v docker >/dev/null 2>&1; then
  say "Installing Docker"
  curl -fsSL https://get.docker.com | sudo sh
  sudo usermod -aG docker "$USER" || true
fi
sudo systemctl enable --now docker >/dev/null

# --- 2. Host firewall ----------------------------------------------------------------------
say "Opening ports 80 and 443 in the VM firewall"
for rule in "tcp 80" "tcp 443" "udp 443"; do
  read -r proto port <<< "$rule"
  if ! sudo iptables -C INPUT -p "$proto" --dport "$port" -m state --state NEW -j ACCEPT 2>/dev/null; then
    # Insert at the top so it is evaluated before Oracle's default REJECT rule.
    sudo iptables -I INPUT 1 -p "$proto" --dport "$port" -m state --state NEW -j ACCEPT
  fi
done
if command -v netfilter-persistent >/dev/null 2>&1; then
  sudo netfilter-persistent save >/dev/null
else
  sudo DEBIAN_FRONTEND=noninteractive apt-get install -y -qq iptables-persistent >/dev/null
  sudo netfilter-persistent save >/dev/null
fi

# --- 3. Settings (.env) --------------------------------------------------------------------
random() { openssl rand -base64 48 | tr -dc 'A-Za-z0-9' | head -c "$1"; }

if [[ -f .env ]]; then
  say ".env already exists - keeping your settings"
else
  say "Creating .env"
  PUBLIC_IP="$(curl -fsS https://checkip.amazonaws.com | tr -d '[:space:]')"
  DOMAIN="${DOMAIN:-${PUBLIC_IP//./-}.sslip.io}"
  if [[ -z "${ACME_EMAIL:-}" ]]; then
    read -rp "Email for Let's Encrypt certificate notices: " ACME_EMAIL
  fi
  ADMIN_PASSWORD="$(random 20)"
  umask 077
  cat > .env <<EOF
MYSQL_DATABASE=employee_db
MYSQL_USER=employee
MYSQL_PASSWORD=$(random 24)
MYSQL_ROOT_PASSWORD=$(random 24)
JWT_SECRET=$(random 48)
JWT_EXPIRATION_MS=3600000
APP_ADMIN_PASSWORD=${ADMIN_PASSWORD}
APP_READONLY_PASSWORD=$(random 20)
APP_READONLY_ENABLED=false
DOMAIN=${DOMAIN}
ACME_EMAIL=${ACME_EMAIL}
EOF
  umask 022
  CREATED_ENV=1
fi

# --- 4. Build and start --------------------------------------------------------------------
say "Building and starting the containers (first build takes a few minutes)"
"${COMPOSE[@]}" up -d --build

say "Waiting for the API to become healthy"
for _ in $(seq 1 60); do
  status="$(sudo docker inspect -f '{{.State.Health.Status}}' employee-management-api 2>/dev/null || true)"
  [[ "$status" == "healthy" ]] && break
  sleep 5
done
"${COMPOSE[@]}" ps

DOMAIN_NOW="$(grep '^DOMAIN=' .env | cut -d= -f2-)"
say "Done"
echo "App URL:   https://${DOMAIN_NOW}   (the HTTPS certificate can take a minute on first visit)"
if [[ "${CREATED_ENV:-0}" == 1 ]]; then
  echo "Admin:     av.chen / ${ADMIN_PASSWORD}"
  echo "           Save this password now - it is stored only in ${APP_DIR}/.env"
fi
echo "Logs:      ${COMPOSE[*]} logs -f"
