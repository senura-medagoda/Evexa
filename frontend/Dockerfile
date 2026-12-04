# ---- dependencies (cached until package*.json changes) ----
FROM node:26-alpine AS deps
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci

# ---- unit tests (only runs with: docker build --target test .) ----
FROM deps AS test
COPY . .
RUN npm test -- --watch=false

# ---- production build ----
FROM deps AS build
COPY . .
RUN npm run build

# ---- runtime: static files served by nginx, running as a non-root user ----
FROM nginxinc/nginx-unprivileged:stable-alpine
# Apply any available OS security updates on top of the base image.
USER root
RUN apk upgrade --no-cache
USER 101
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/frontend/browser /usr/share/nginx/html
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=3s CMD wget -qO- http://127.0.0.1:8080/healthz || exit 1
