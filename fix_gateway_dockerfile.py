path = "services/gateway-service/Dockerfile"
with open(path) as f:
    content = f.read()

old = """RUN VITE_API_BASE_URL=/api \\
    VITE_STRIPE_PUBLISHABLE_KEY=${VITE_STRIPE_PUBLISHABLE_KEY} \\
    VITE_GOOGLE_CLIENT_ID=${VITE_GOOGLE_CLIENT_ID} \\
    npm run build"""

new = """RUN VITE_API_BASE_URL= \\
    VITE_STRIPE_PUBLISHABLE_KEY=${VITE_STRIPE_PUBLISHABLE_KEY} \\
    VITE_GOOGLE_CLIENT_ID=${VITE_GOOGLE_CLIENT_ID} \\
    npm run build"""

if old not in content:
    raise SystemExit("pattern not found")

content = content.replace(old, new, 1)
with open(path, "w") as f:
    f.write(content)
print("patched")
