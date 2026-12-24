#!/usr/bin/env bash
# Run once on the production server, from the project folder:
#   bash scripts/setup-deploy-access.sh
# Checks the server is ready, then creates an SSH key that can only run
# server-deploy.sh. Safe to run again: it replaces the earlier key.
set -euo pipefail

APP_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
MARK=mentimentor-github-deploy
cd "$APP_DIR"

problems=0
problem() { echo "  FIX:  $*"; problems=$((problems + 1)); }
warn() { echo "  NOTE: $*"; }
# Compose lets the shell override .env, but a server normally sets these only in .env.
env_value() { sed -n "s/^[[:space:]]*$1=//p" .env | tail -n 1 | sed -E "s/[[:space:]]+#.*$//; s/^[\"']//; s/[\"'[:space:]]*$//"; }

echo "Checking the server..."
for tool in git docker curl flock ssh-keygen gzip; do
    command -v "$tool" >/dev/null || problem "$tool is not installed."
done
docker compose ps >/dev/null 2>&1 || problem "this user cannot run 'docker compose' here."
for service in nginx frontend backend postgres; do
    [[ -n "$(docker compose ps -q "$service" 2>/dev/null)" ]] || problem "$service is not running from this folder."
done
[[ "$(git rev-parse --abbrev-ref HEAD)" == main ]] || problem "the project is not on the main branch."
[[ -z "$(git status --porcelain --untracked-files=no)" ]] || problem "project files were edited on the server (see: git status)."
GIT_TERMINAL_PROMPT=0 git fetch -q origin main 2>/dev/null || problem "cannot download from GitHub (git fetch origin main)."
[[ -r /etc/ssh/ssh_host_ed25519_key.pub ]] || problem "the server has no ed25519 host key."

if [[ -f .env ]]; then
    jwt="$(env_value JWT_SECRET)"
    if ((${#jwt} < 32)) || [[ "$jwt" == change-me* ]]; then
        problem "JWT_SECRET in .env is missing, short or the public example. Replace it with the output of: openssl rand -hex 32"
    fi
    if [[ -z "$(env_value CASHFREE_APP_ID)" || -z "$(env_value CASHFREE_SECRET_KEY)" || "$(env_value CASHFREE_ENABLED)" == false ]]; then
        warn "Cashfree is not set up in .env, so customers will see that online payment is unavailable."
    elif [[ "$(env_value CASHFREE_ENV)" != prod* ]]; then
        warn "Cashfree is in test mode (CASHFREE_ENV is not production), so no real money is collected."
    fi
else
    problem ".env is missing."
fi

if ((problems)); then
    echo "Nothing was set up. Fix the $problems item(s) above and run this again."
    exit 1
fi

umask 077
mkdir -p ~/.ssh
touch ~/.ssh/authorized_keys
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
ssh-keygen -q -t ed25519 -N '' -C "$MARK" -f "$tmp/key"
grep -v " $MARK\$" ~/.ssh/authorized_keys >"$tmp/keys" || true
# Do not glue the new entry onto a last line that has no newline.
{
    cat "$tmp/keys"
    printf 'restrict,command="bash %s/scripts/server-deploy.sh" %s\n' "$APP_DIR" "$(cat "$tmp/key.pub")"
} >"$tmp/authorized_keys"
cat "$tmp/authorized_keys" >~/.ssh/authorized_keys

read -r _ _ server_ip server_port <<<"${SSH_CONNECTION:-- - unknown 22}"
cat <<EOF

Server is ready. Add these five secrets on GitHub:
Settings > Secrets and variables > Actions > New repository secret

DEPLOY_HOST
$server_ip
(use the public IP address you log in to, if this one is different)

DEPLOY_PORT
$server_port

DEPLOY_USER
$(id -un)

DEPLOY_HOST_KEY
$(cut -d' ' -f1,2 /etc/ssh/ssh_host_ed25519_key.pub)

DEPLOY_SSH_KEY (copy every line, including BEGIN and END)
$(cat "$tmp/key")

The key is not saved on this server. Do not send it to anyone or paste it in a chat.
EOF
