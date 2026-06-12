path = "services/gateway-service/src/main/java/com/mcr/rental/gateway/JwtAuthenticationFilter.java"
with open(path) as f:
    content = f.read()

old = '''            || path.startsWith("/api/promo-codes/validate")
            || path.startsWith("/api/reviews")
            || path.startsWith("/assets/")'''

new = '''            || path.startsWith("/api/promo-codes/validate")
            || path.startsWith("/api/reviews")
            || path.startsWith("/api/contracts/sign/")
            || path.startsWith("/assets/")'''

count = content.count(old)
if count == 0:
    raise SystemExit("Pattern not found - check file manually")

content = content.replace(old, new, 1)
with open(path, "w") as f:
    f.write(content)

print("Patched JwtAuthenticationFilter.java - added /api/contracts/sign/ to public paths")
