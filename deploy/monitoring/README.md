# Monitoring

Generic Prometheus alert rules and a Grafana dashboard for a ClanStats
installation. Where Prometheus, Grafana and Alertmanager run, which addresses
they scrape and who receives alerts is configured per installation, outside
this repository.

| File | Content |
|---|---|
| [prometheus/alerts.yml](prometheus/alerts.yml) | Alert rules |
| [prometheus/alerts.test.yml](prometheus/alerts.test.yml) | Unit tests of the rules (`promtool test rules`), run in CI |
| [grafana/clanstats.json](grafana/clanstats.json) | Dashboard: availability, collection, HTTP API, runtime |

## What Prometheus needs to scrape

| Job name | Target | Purpose |
|---|---|---|
| `clanstats-backend` | The backend's management port (`CLANSTATS_MANAGEMENT_PORT`, default 8081), path `/actuator/prometheus` | Application metrics |
| `clanstats-frontend` | A [blackbox exporter](https://github.com/prometheus/blackbox_exporter) HTTP probe of the frontend's `/healthz` | Optional: frontend availability (`probe_success`) |
| any name | The node exporter on each host, port 9100 (installed by the provisioning) | Host metrics and the backup metric |

The management port is not routed to the internet; Prometheus reaches it on
the internal network. The rules match the job names above. With other job
names, adapt the `job` matchers.

The daily backup (`deploy/backup/clanstats-backup`) reports success as the
gauge `clanstats_backup_last_success_timestamp_seconds` (Unix time of the last
successful backup) through the textfile collector of the node exporter.

## Metrics of the backend

| Metric | Meaning |
|---|---|
| `clanstats_health` | 1 while the health check passes (including the database), 0 otherwise |
| `clanstats_coc_api_responses_total{type, outcome}` | Clash of Clans API responses by job type and outcome (`Success`, `NotFound`, `AccessDenied`, `InvalidKey`, `Throttled`, `Maintenance`, `ServerError`, `BadRequest`, `Timeout`, `NetworkError`) |
| `clanstats_coc_api_requests_available` | Remaining rate budget: requests that could be sent now without waiting, over all API keys |
| `clanstats_collector_jobs_due{type}` | Pending jobs that are due |
| `clanstats_collector_job_lag_seconds{type}` | Time between a job becoming due and a worker starting it (timer) |
| `clanstats_collector_job_duration_seconds{type}` | Time a worker needs for a job, including waiting for the rate limit (timer) |
| `clanstats_collector_clan_last_collected_seconds{clan}` | Unix time of the latest successful fetch of each tracked clan |
| `http_server_requests_seconds{uri, status}` | HTTP requests to the backend (Spring Boot) |
| `jvm_*`, `process_*`, `hikaricp_*` | Runtime and database connection pool (Spring Boot) |

## Alerts

| Alert | Fires when | Severity |
|---|---|---|
| `ClanStatsBackendDown` | The backend's metrics cannot be scraped for 5 minutes | critical |
| `ClanStatsBackendUnhealthy` | The health check fails for 5 minutes | critical |
| `ClanStatsFrontendDown` | The frontend probe fails for 5 minutes | critical |
| `ClanStatsServerErrors` | More than 5% of requests answer with 5xx for 10 minutes | warning |
| `ClanStatsCollectionBehind` | A tracked clan was not collected for over 30 minutes, for 10 minutes | warning |
| `ClanStatsJobsLate` | Jobs start more than 15 minutes late, for 30 minutes | warning |
| `ClanStatsApiKeyInvalid` | The Clash of Clans API rejected a key in the last 10 minutes | critical |
| `ClanStatsApiErrors` | More than 20% of API requests fail (maintenance excluded), for 30 minutes | warning |
| `ClanStatsBackupMissing` | No successful backup for 26 hours, for 1 hour | critical |

Alerts carry a `severity` label for routing in Alertmanager. The thresholds are
defaults for a few tracked clans; change them in `alerts.yml` and its tests
together.

## Checking changes

```bash
promtool check rules deploy/monitoring/prometheus/alerts.yml
promtool test rules deploy/monitoring/prometheus/alerts.test.yml
```

## Dashboard

Import `grafana/clanstats.json` in Grafana or provision it from a file. It asks
for the Prometheus data source and the backend's job (`clanstats-backend` by
default), so it contains no addresses of an installation.
