# cache bust - v5
FROM node:20-alpine AS build
WORKDIR /app
COPY package*.json ./
RUN npm ci
COPY . .
RUN npm run build \
    && echo "=== dist root ===" \
    && ls -la /app/dist/ \
    && echo "=== dist/assets ===" \
    && ls -la /app/dist/assets/

FROM nginx:alpine
# Remove the default nginx config to avoid conflicts
RUN rm -f /etc/nginx/conf.d/default.conf

# Copy built assets and custom nginx config
COPY --from=build /app/dist /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf

# Ensure the assets directory exists, set ownership and permissions
# nginx worker runs as the 'nginx' user inside the container
RUN mkdir -p /usr/share/nginx/html/assets \
    && chown -R nginx:nginx /usr/share/nginx/html \
    && find /usr/share/nginx/html -type d -exec chmod 755 {} \; \
    && find /usr/share/nginx/html -type f -exec chmod 644 {} \; \
    && echo "=== html root ===" \
    && ls -la /usr/share/nginx/html/ \
    && echo "=== html/assets ===" \
    && ls -la /usr/share/nginx/html/assets/ \
    && nginx -t

EXPOSE 80
CMD ["nginx", "-g", "daemon off;"]