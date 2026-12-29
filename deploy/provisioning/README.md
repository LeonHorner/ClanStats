# Provisioning

An Ansible playbook that turns a fresh Ubuntu 24.04 host (or a newer release)
into a ClanStats host for one environment (Ansible needs Python 3.12 or later
on the machine that runs it). It can be run again at any time;
a second run changes nothing.

It installs and configures:

- Docker with the Compose plugin (from Docker's repository, signing key
  checked), unless Docker with Compose is already present;
- daily security updates of the distribution and Docker
  (`unattended-upgrades`); reboots only if `clanstats_automatic_reboot` is set;
- SSH with keys only and without root login;
- an nftables firewall: inbound only SSH from `clanstats_ssh_allowed_from`;
  the router port only from `clanstats_proxy_addresses` and the metrics port
  only from `clanstats_monitoring_addresses`. Docker publishes ports past the
  usual input rules, so these two are filtered on the forward path. The
  firewall is its own table with its own unit (`clanstats-firewall`), so
  restarting it never touches Docker's rules;
- backups: restic, the backup script, its settings and the daily and hourly
  timers, which start once `clanstats_backup_password` has been passed (see
  [operations](../../docs/operations.md#backups)); the node exporter for host
  metrics and the backup metric, reachable only from the monitoring;
- the deploy user, the directories, `compose.yaml`, the router configuration,
  the deployment agent with its settings and its systemd timer. The timer
  starts once `clanstats.env` and the agent's token exist.

Everything specific to an installation is input: the inventory with host
names, addresses and environment URLs belongs to the installation's private
configuration, and the agent's token is passed at runtime. See
[inventory.example.yml](inventory.example.yml) and the variables in
[roles/clanstats/defaults/main.yml](roles/clanstats/defaults/main.yml).

## Running it

```bash
cd deploy/provisioning
python3 -m venv .venv && .venv/bin/pip install -r requirements.txt
.venv/bin/ansible-playbook -i <inventory> playbook.yml \
  -e @<file with clanstats_github_token, clanstats_backup_password and
      clanstats_backup_environment, from the password manager>
```

Run it from a checkout of the release the hosts should run, so that
`compose.yaml` and the agent match the deployed version. After the first run,
put `clanstats.env` (from [../clanstats.env.example](../clanstats.env.example))
and the legal documents on the host and run the playbook again; the agent then
starts and carries out the next deployment.

## Building a host again

A lost host is rebuilt from: this repository, the installation's inventory and
settings, the secrets in the password manager and the newest backup. Provision
the new host, put `clanstats.env` and the legal documents in place, restore
the database (see [operations](../../docs/operations.md)) and deploy the
running version with **Actions → Deploy**.

## Checks

CI runs `ansible-lint` and provisions its own disposable runner with
[tests/run.sh](tests/run.sh): it checks the installed files, SSH, the timer, the
firewall from a separate network namespace and its place in the boot order, and
that a second run changes nothing. Do not run `tests/run.sh` on a real host.
