path = "frontend/Dockerfile"
with open(path) as f:
    content = f.read()

old = """COPY . .
RUN VITE_API_BASE_URL=${VITE_API_BASE_URL} VITE_GOOGLE_CLIENT_ID=${VITE_GOOGLE_CLIENT_ID} VITE_STRIPE_PUBLISHABLE_KEY=${VITE_STRIPE_PUBLISHABLE_KEY} npm run build \\
    && echo "=== dist root ===" \\
    && ls -la /app/dist/ \\
    && echo "=== dist/assets ===" \\
    && ls -la /app/dist/assets/"""

new = """COPY . .
RUN rm -rf node_modules/.vite dist
RUN VITE_API_BASE_URL=${VITE_API_BASE_URL} VITE_GOOGLE_CLIENT_ID=${VITE_GOOGLE_CLIENT_ID} VITE_STRIPE_PUBLISHABLE_KEY=${VITE_STRIPE_PUBLISHABLE_KEY} npm run build \\
    && echo "=== dist root ===" \\
    && ls -la /app/dist/ \\
    && echo "=== dist/assets ===" \\
    && ls -la /app/dist/assets/ \\
    && echo "=== index.html script tag ===" \\
    && grep -o 'index-[A-Za-z0-9]*\\.js' /app/dist/index.html"""

if old not in content:
    raise SystemExit("pattern not found")

content = content.replace(old, new, 1)
with open(path, "w") as f:
    f.write(content)
print("patched")
