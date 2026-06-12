path = "services/gateway-service/src/main/resources/application.yml"
with open(path) as f:
    lines = f.readlines()

# Remove trailing blank lines and the duplicate frontend block at the end
# Find the last occurrence of "jwt:" line and keep everything up to and including
# the jwt.secret line, dropping anything after it.
for i, line in enumerate(lines):
    if line.strip().startswith("secret:") and "jwt" in "".join(lines[max(0,i-2):i+1]):
        jwt_secret_idx = i
        break

new_lines = lines[:jwt_secret_idx+1]
with open(path, "w") as f:
    f.writelines(new_lines)

print("Trimmed trailing content. New tail:")
print("".join(new_lines[-5:]))
