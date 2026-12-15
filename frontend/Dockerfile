# syntax=docker/dockerfile:1
# Server-side rendering server of the frontend. The server bundle contains its dependencies, so the
# runtime image holds only Node.js and the build output.
ARG NODE_IMAGE=node:24-alpine@sha256:0b019592717d952c939500c73f855a8441f7b6d0b9ad4b4cdcaf086c7de477c4

FROM ${NODE_IMAGE} AS build
WORKDIR /build
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
RUN npm run build

FROM ${NODE_IMAGE}
WORKDIR /app
# Owned by root and read-only for the node user that runs the server.
COPY --from=build /build/dist/frontend ./
USER node
ENV NODE_ENV=production PORT=4000
EXPOSE 4000
# Set per installation: NG_ALLOWED_HOSTS (the public host names), CLANSTATS_API_URL (the backend's
# internal address) and CLANSTATS_LEGAL_DIR (a mounted directory with the legal documents).
HEALTHCHECK --interval=30s --timeout=5s --start-period=15s --retries=3 \
    CMD wget -q -O /dev/null "http://127.0.0.1:${PORT}/healthz" || exit 1
CMD ["node", "server/server.mjs"]
