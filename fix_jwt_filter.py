path = "services/booking-service/src/main/java/com/mcr/rental/booking/config/JwtAuthFilter.java"
with open(path) as f:
    content = f.read()

old = """            } catch (Exception e) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                return;
            }"""

new = """            } catch (Exception e) {
                SecurityContextHolder.clearContext();
            }"""

if old not in content:
    raise SystemExit("Pattern not found - check file manually")

content = content.replace(old, new)
with open(path, "w") as f:
    f.write(content)

print("Patched JwtAuthFilter.java")
