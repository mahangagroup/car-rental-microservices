import re

path = "services/gateway-service/src/main/resources/application.yml"
with open(path) as f:
    content = f.read()

frontend_block = """        - id: frontend
          uri: ${FRONTEND_SERVICE_URL:http://frontend.railway.internal:80}
          predicates:
            - Path=/**

"""

marker = "      default-filters:"
idx = content.index(marker)
content = content[:idx] + frontend_block + content[idx:]

with open(path, "w") as f:
    f.write(content)

print("Inserted frontend route before default-filters.")
