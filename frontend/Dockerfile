FROM node:20-alpine AS build
WORKDIR /app
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ .
RUN npm run build && ls -la /app/dist/assets/

FROM nginx:alpine
COPY --from=build /app/dist /usr/share/nginx/html
RUN find /usr/share/nginx/html -type d -exec chmod 755 {} \; \
    && find /usr/share/nginx/html -type f -exec chmod 644 {} \;

# Debug: print permissions and active config
RUN ls -la /usr/share/nginx/html/assets/ \
    && cat /etc/nginx/conf.d/default.conf \
    && nginx -t

COPY frontend/nginx.conf /etc/nginx/conf.d/default.conf
RUN nginx -t
EXPOSE 80
CMD ["nginx", "-g", "daemon off;"]