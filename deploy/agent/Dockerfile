# The deployment agent for Coolify (see deploy/coolify/README.md). It uses only the standard library.
FROM python:3.14-alpine@sha256:9d944bbbe74e157fd2489f44c5217fdf29c5edde90a11f1a99626570ae0ce193
RUN adduser -S -D -H -u 10001 agent && mkdir /state && chown agent /state
WORKDIR /app
COPY clanstats_deploy.py clanstats_deploy_coolify.py ./
USER agent
ENV PYTHONUNBUFFERED=1 PYTHONDONTWRITEBYTECODE=1
CMD ["python3", "clanstats_deploy_coolify.py"]
