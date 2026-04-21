# cache bust - v6
FROM node:20-alpine AS build
ARG VITE_API_BASE_URL
WORKDIR /app
COPY package*.json ./
RUN npm ci
COPY . .
RUN VITE_API_BASE_URL=${VITE_API_BASE_URL} npm run build \
    && echo "=== dist root ===" \
    && ls -la /app/dist/ \
    && echo "=== dist/assets ===" \
    && ls -la /app/dist/assets/

FROM nginx:alpine
# Remove the default nginx config to avoid conflicts
RUN rm -f /etc/nginx/conf.d/default.conf

# Copy built assets — trailing slash on source ensures directory contents
# are copied rather than the directory itself
COPY --from=build /app/dist/ /usr/share/nginx/html/
COPY nginx.conf /etc/nginx/conf.d/default.conf

# Set ownership and permissions, then verify the copy succeeded
RUN chown -R nginx:nginx /usr/share/nginx/html \
    && find /usr/share/nginx/html -type d -exec chmod 755 {} \; \
    && find /usr/share/nginx/html -type f -exec chmod 644 {} \; \
    && echo "=== html root ===" \
    && ls -la /usr/share/nginx/html/ \
    && echo "=== html/assets ===" \
    && ls -la /usr/share/nginx/html/assets/ \
    && nginx -t

EXPOSE 80
CMD ["nginx", "-g", "daemon off;"]