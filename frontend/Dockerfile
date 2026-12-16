FROM node:22-alpine AS builder

WORKDIR /app

COPY package.json package-lock.json ./
RUN npm ci

COPY . .

ARG VITE_API_BASE_URL=http://localhost:8080
ARG VITE_API_TIMEOUT_MS=10000
ARG VITE_WS_BASE_URL=ws://localhost:8080/ws
ARG VITE_CAPTCHA_ENABLED=false
ARG VITE_CAPTCHA_PROVIDER=hcaptcha
ARG VITE_CAPTCHA_SITE_KEY=

ENV VITE_API_BASE_URL=${VITE_API_BASE_URL}
ENV VITE_API_TIMEOUT_MS=${VITE_API_TIMEOUT_MS}
ENV VITE_WS_BASE_URL=${VITE_WS_BASE_URL}
ENV VITE_CAPTCHA_ENABLED=${VITE_CAPTCHA_ENABLED}
ENV VITE_CAPTCHA_PROVIDER=${VITE_CAPTCHA_PROVIDER}
ENV VITE_CAPTCHA_SITE_KEY=${VITE_CAPTCHA_SITE_KEY}

RUN npm run build

FROM nginx:1.27-alpine

COPY nginx/default.conf /etc/nginx/conf.d/default.conf
COPY --from=builder /app/dist /usr/share/nginx/html

EXPOSE 80

CMD ["nginx", "-g", "daemon off;"]
