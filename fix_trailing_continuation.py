path = "frontend/Dockerfile"
with open(path) as f:
    content = f.read()

old = "    && ls -la /app/dist/assets/ \\\n\n\n\n"
new = "    && ls -la /app/dist/assets/\n\n"

if old not in content:
    raise SystemExit("pattern not found")

content = content.replace(old, new, 1)
with open(path, "w") as f:
    f.write(content)
print("patched")
