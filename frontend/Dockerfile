FROM node:20-alpine AS build
WORKDIR /app
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ .
RUN npm run build && ls -la /app/dist/assets/

FROM nginx:alpine

# Cache bust arg - forces rebuild of all layers below this line
ARG CACHEBUST=1

COPY --from=build /app/dist /usr/share/nginx/html
COPY frontend/nginx.conf /etc/nginx/conf.d/default.conf

RUN find /usr/share/nginx/html -type d -exec chmod 755 {} \; \
    && find /usr/share/nginx/html -type f -exec chmod 644 {} \; \
    && ls -la /usr/share/nginx/html/assets/ \
    && nginx -t

EXPOSE 80
CMD ["nginx", "-g", "daemon off;"]