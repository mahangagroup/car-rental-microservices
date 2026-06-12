path = "frontend/nginx.conf"
with open(path) as f:
    content = f.read()

blocks_to_fix = [
    """    location /sign-contract/ {
        try_files $uri $uri/ /index.html;
    }""",
    """    location /book/ {
        try_files $uri $uri/ /index.html;
    }""",
    """    location /admin/ {
        try_files $uri $uri/ /index.html;
    }""",
    """    location / {
        try_files $uri $uri/ /index.html;
    }""",
]

names = ["sign-contract", "book", "admin", "/"]
for old, name in zip(blocks_to_fix, names):
    if old not in content:
        raise SystemExit(f"pattern not found for {name}")
    new = old.replace(
        "try_files $uri $uri/ /index.html;",
        'add_header Cache-Control "no-store, no-cache, must-revalidate";\n        add_header Pragma "no-cache";\n        try_files $uri $uri/ /index.html;'
    )
    content = content.replace(old, new, 1)

with open(path, "w") as f:
    f.write(content)
print("patched all SPA fallback locations")
