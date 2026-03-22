FROM node:20-alpine AS build
WORKDIR /app
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ .
RUN npm run build && ls -la /app/dist/assets/

FROM nginx:alpine
COPY --from=build /app/dist /usr/share/nginx/html
RUN chmod -R 755 /usr/share/nginx/html
RUN ls -la /usr/share/nginx/html/assets/
COPY frontend/nginx.conf /etc/nginx/conf.d/default.conf

# ADD THIS — prints your config at build time so you can verify it
RUN cat /etc/nginx/conf.d/default.conf

EXPOSE 80
CMD ["nginx", "-g", "daemon off;"]