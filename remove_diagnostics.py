path = "frontend/Dockerfile"
with open(path) as f:
    content = f.read()

# Remove first diagnostic addition
old1 = '''    && echo "=== index.html script tag ===" \\
    && (grep -o 'index-[A-Za-z0-9]*\\.js' /app/dist/index.html || true)'''
content = content.replace(old1, "", 1)

# Remove second diagnostic (from PR #47) - find and remove the whole RUN line
old2 = '\nRUN echo "=== index.html asset hash ===" && cat /app/dist/index.html | grep -o \'index-[a-zA-Z0-9]*\\.js\'\n'
content = content.replace(old2, "\n", 1)

with open(path, "w") as f:
    f.write(content)
print("patched")
print(content)
