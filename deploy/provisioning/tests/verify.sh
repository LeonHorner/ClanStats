#!/usr/bin/env bash
# Checks a host provisioned by tests/run.sh. Usage: verify.sh without-settings|with-settings
set -euo pipefail

stage=${1:?stage}
fail() { echo "FAILED: $1" >&2; exit 1; }
ok() { echo "ok: $1"; }

grep -qw docker <<<"$(id -nG clanstats-deploy)" || fail "the deploy user is in the docker group"
ok "the deploy user is in the docker group"
for file in /srv/clanstats/environment/compose.yaml /srv/clanstats/environment/router/nginx.conf \
  /opt/clanstats/agent/clanstats_deploy.py /etc/clanstats/deploy.env; do
  [ -f "$file" ] || fail "$file exists"
done
ok "the Compose stack, the agent and its settings are installed"
grep -qx 'CLANSTATS_ENVIRONMENT=staging' /etc/clanstats/deploy.env || fail "the agent settings name the environment"
[ "$(stat -c '%U %a' /etc/clanstats/github-token)" = "clanstats-deploy 600" ] || fail "only the deploy user reads the token"
ok "only the deploy user reads the token"
sshd_settings=$(sshd -T)
grep -qx 'passwordauthentication no' <<<"$sshd_settings" || fail "SSH accepts no passwords"
grep -qx 'permitrootlogin no' <<<"$sshd_settings" || fail "SSH accepts no root login"
ok "SSH accepts keys only and no root login"
[ -f /etc/apt/apt.conf.d/52clanstats-upgrades ] || fail "security updates are installed automatically"
ok "security updates are installed automatically"
docker compose version >/dev/null || fail "Docker with Compose is installed"
ok "Docker with Compose is installed"
[ -x /usr/local/bin/clanstats-backup ] || fail "the backup script is installed"
[ "$(stat -c '%U %a' /etc/clanstats/backup.env)" = "root 600" ] || fail "only root reads the backup settings"
grep -qx 'RESTIC_REPOSITORY=/var/tmp/clanstats-offsite' /etc/clanstats/backup.env || fail "the backup settings name the repository"
[ "$(stat -c '%u %a' /srv/clanstats/backups/wal)" = "70 700" ] || fail "only PostgreSQL writes the WAL archive"
for timer in clanstats-backup.timer clanstats-backup-sync.timer; do
  systemctl is-active --quiet "$timer" || fail "$timer runs"
done
ok "backups are configured and scheduled; only PostgreSQL writes the WAL archive"
systemctl is-active --quiet prometheus-node-exporter || fail "the node exporter runs"
ok "the node exporter runs"
# An ordering cycle makes systemd drop units at boot, for example docker.socket. Which one it drops
# differs between hosts, so this checks the order itself and not only which units run.
firewall_after=$(systemctl show --property=After --value clanstats-firewall)
! grep -qw 'sysinit.target' <<<"$firewall_after" || fail "the firewall does not wait for sysinit.target, which waits for it"
boot_order=$(systemd-analyze verify --man=no default.target 2>&1 || true)
! grep -q 'Found dependency on clanstats-firewall\|clanstats-firewall.*ordering cycle' <<<"$boot_order" \
  || fail "the firewall is not part of an ordering cycle at boot"
ok "the firewall causes no ordering cycle at boot"

if [ "$stage" = without-settings ]; then
  ! systemctl is-active --quiet clanstats-deploy.timer || fail "the agent waits for its settings"
  ok "the agent waits for its settings"
  exit 0
fi
systemctl is-active --quiet clanstats-deploy.timer || fail "the agent looks for deployments"
systemctl is-enabled --quiet clanstats-deploy.timer || fail "the agent starts at boot"
ok "the agent looks for deployments, also after a reboot"

# The firewall: a client network with an outside address (.2), the proxy (.3) and the monitoring
# (.4) reaches this host through a veth pair, like traffic from other hosts.
cleanup() {
  ip netns del clanstats-client 2>/dev/null || true
  ip link del clanstats-veth 2>/dev/null || true
  docker rm -f clanstats-firewall-test >/dev/null 2>&1 || true
}
trap cleanup EXIT
ip netns add clanstats-client
ip link add clanstats-veth type veth peer name eth0 netns clanstats-client
ip addr add 10.200.0.1/24 dev clanstats-veth
ip link set clanstats-veth up
for address in 10.200.0.2 10.200.0.3 10.200.0.4; do
  ip netns exec clanstats-client ip addr add "$address/24" dev eth0
done
ip netns exec clanstats-client ip link set eth0 up
ip netns exec clanstats-client ip link set lo up
# Restarting or reloading the firewall must leave Docker's rules alone, or no container could start.
systemctl restart clanstats-firewall
systemctl reload clanstats-firewall
docker run -d --name clanstats-firewall-test -p 8080:80 -p 8081:80 \
  nginx:1.29-alpine@sha256:5616878291a2eed594aee8db4dade5878cf7edcb475e59193904b198d9b830de >/dev/null
for _ in $(seq 1 30); do curl -sf -o /dev/null http://127.0.0.1:8080/ && break; sleep 1; done

reach() { # source port
  ip netns exec clanstats-client curl -s -o /dev/null --max-time 3 --interface "$1" "http://10.200.0.1:$2/"
}
reach 10.200.0.3 8080 || fail "the proxy reaches the router port"
ok "the proxy reaches the router port"
! reach 10.200.0.2 8080 || fail "other hosts do not reach the router port"
ok "other hosts do not reach the router port"
reach 10.200.0.4 8081 || fail "the monitoring reaches the metrics port"
! reach 10.200.0.3 8081 || fail "the proxy does not reach the metrics port"
ok "only the monitoring reaches the metrics port"
ssh_reach() { ip netns exec clanstats-client nc -z -w 3 -s "$1" 10.200.0.1 22; }
! ssh_reach 10.200.0.2 || fail "other hosts do not reach SSH"
ssh_reach 10.200.0.4 || fail "the administration network reaches SSH"
ok "only the administration network reaches SSH"
node_exporter_reach() { ip netns exec clanstats-client curl -s -o /dev/null --max-time 3 --interface "$1" http://10.200.0.1:9100/metrics; }
node_exporter_reach 10.200.0.4 || fail "the monitoring reaches the node exporter"
! node_exporter_reach 10.200.0.2 || fail "other hosts do not reach the node exporter"
ok "only the monitoring reaches the node exporter"
