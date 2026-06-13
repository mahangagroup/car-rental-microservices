import subprocess
path = "frontend/Dockerfile"
with open(path) as f:
    content = f.read()

ts = subprocess.check_output(["date", "+%s"]).decode().strip()

old = """ARG CACHEBUST=3
RUN echo "Cache bust: $CACHEBUST\""""

new = f'RUN echo "Cache bust: {ts}"'

if old not in content:
    raise SystemExit("pattern not found")

content = content.replace(old, new, 1)
with open(path, "w") as f:
    f.write(content)
print(f"patched with literal timestamp {ts}")
