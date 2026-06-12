path = "frontend/Dockerfile"
with open(path) as f:
    content = f.read()

old = """ARG CACHEBUST=2
COPY --from=build /app/dist/ /usr/share/nginx/html/"""

new = """ARG CACHEBUST=2
RUN echo "Cache bust: $CACHEBUST"
COPY --from=build /app/dist/ /usr/share/nginx/html/"""

if old not in content:
    raise SystemExit("pattern not found")

content = content.replace(old, new, 1)
with open(path, "w") as f:
    f.write(content)
print("patched")
