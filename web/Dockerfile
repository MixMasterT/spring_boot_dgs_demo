# syntax=docker/dockerfile:1
#
# Production image for the web app: a multi-stage build.
#
#   1. build    - Node: install exact dependencies, type-check, bundle with Vite -> dist/
#   2. runtime  - nginx: serve dist/ and forward the API paths to Spring
#
# Node and node_modules stay in the build stage; the image is nginx plus static files.

# ------------------------------------------------------------------ 1. build
FROM node:24-alpine AS build
WORKDIR /app

# Dependency manifests first, sources second (same caching idea as the API's Dockerfile).
COPY package.json package-lock.json ./
# npm ci installs exactly what package-lock.json lists, and fails if the two disagree.
RUN --mount=type=cache,target=/root/.npm npm ci

COPY . .
# "build" = tsc --noEmit && vite build: a type error fails the image build.
RUN npm run build

# ------------------------------------------------------------------ 2. runtime
FROM nginx:stable-alpine AS runtime

# Where Spring is, as host:port. The nginx image fills ${API_UPSTREAM} into files in
# /etc/nginx/templates/ when the container starts, so one image works in any setup.
ENV API_UPSTREAM=api:8080

COPY nginx.conf.template /etc/nginx/templates/default.conf.template
COPY proxy-headers.inc /etc/nginx/conf.d/proxy-headers.inc
COPY --from=build /app/dist /usr/share/nginx/html

EXPOSE 80
