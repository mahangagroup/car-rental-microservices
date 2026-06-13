# cache bust - v7
FROM node:20-alpine AS build
ARG VITE_API_BASE_URL
ARG VITE_GOOGLE_CLIENT_ID
ARG VITE_STRIPE_PUBLISHABLE_KEY
WORKDIR /app
COPY package*.json ./
RUN npm ci
COPY . .
RUN rm -rf node_modules/.vite dist
RUN VITE_API_BASE_URL=${VITE_API_BASE_URL} VITE_GOOGLE_CLIENT_ID=${VITE_GOOGLE_CLIENT_ID} VITE_STRIPE_PUBLISHABLE_KEY=${VITE_STRIPE_PUBLISHABLE_KEY} npm run build \
    && echo "=== dist root ===" \
    && ls -la /app/dist/ \
    && echo "=== dist/assets ===" \
    && ls -la /app/dist/assets/ \
    && echo "=== index.html script tag ===" \
    && (grep -o 'index-[A-Za-z0-9]*\.js' /app/dist/index.html || true)

RUN echo "=== index.html asset hash ===" && cat /app/dist/index.html | grep -o 'index-[a-zA-Z0-9]*\.js'

FROM nginx:alpine
# Remove the default nginx config to avoid conflicts
RUN rm -f /etc/nginx/conf.d/default.conf

# Copy built assets — trailing slash on source ensures directory contents
# are copied rather than the directory itself
RUN echo "Cache bust: 1781301902"
COPY --from=build /app/dist/ /usr/share/nginx/html/
COPY nginx.conf /etc/nginx/conf.d/default.conf

# Set ownership and permissions, then verify the copy succeeded
RUN chown -R nginx:nginx /usr/share/nginx/html \
    && find /usr/share/nginx/html -type d -exec chmod 755 {} \; \
    && find /usr/share/nginx/html -type f -exec chmod 644 {} \; \
    && echo "=== html root ===" \
    && ls -la /usr/share/nginx/html/ \
    && echo "=== html/assets ===" \
    && ls -la /usr/share/nginx/html/assets/

EXPOSE 80
CMD ["nginx", "-g", "daemon off;"]