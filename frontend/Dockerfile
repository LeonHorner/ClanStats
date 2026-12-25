# syntax=docker/dockerfile:1
# Server-side rendering server of the frontend. The server bundle contains its dependencies, so the
# runtime image holds only Node.js and the build output.
ARG NODE_IMAGE=node:26-alpine@sha256:5f34ae846dc28d3666d2929d94301a3cf79ca946c36f467525ee869dfb171e33

FROM ${NODE_IMAGE} AS build
WORKDIR /build
COPY package.json package-lock.json ./
RUN npm ci --ignore-scripts --no-audit --no-fund
COPY . .
RUN npm run build

FROM ${NODE_IMAGE}
WORKDIR /app
# Owned by root and read-only for the node user that runs the server.
COPY --from=build /build/dist/frontend ./
USER node
ENV NODE_ENV=production PORT=4000
# The commit the image was built from. The website shows it unless CLANSTATS_VERSION is set.
ARG REVISION=
ENV CLANSTATS_REVISION=${REVISION}
EXPOSE 4000
# Set per installation: NG_ALLOWED_HOSTS (the public host names), CLANSTATS_API_URL (the backend's
# internal address), CLANSTATS_LEGAL_DIR (a mounted directory with the legal documents) and
# CLANSTATS_VERSION (the release the image is deployed as, if any).
HEALTHCHECK --interval=30s --timeout=5s --start-period=15s --retries=3 \
    CMD wget -q -O /dev/null "http://127.0.0.1:${PORT}/healthz" || exit 1
CMD ["node", "server/server.mjs"]
