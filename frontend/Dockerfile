# cache bust - v4
FROM node:20-alpine AS build
WORKDIR /app
COPY package*.json ./
RUN npm ci
COPY . .
RUN npm run build || (echo "ERROR: npm run build failed" && exit 1)
RUN test -d /app/dist && test -f /app/dist/index.html || (echo "ERROR: dist folder is empty or missing index.html" && exit 1)
RUN echo "=== dist folder contents ===" && ls -la /app/dist/

FROM nginx:alpine
COPY --from=build /app/dist /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf
RUN find /usr/share/nginx/html -type d -exec chmod 755 {} \; \
    && find /usr/share/nginx/html -type f -exec chmod 644 {} \; \
    && ls -la /usr/share/nginx/html/assets/ \
    && nginx -t
EXPOSE 80
CMD ["nginx", "-g", "daemon off;"]