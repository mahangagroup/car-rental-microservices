#!/bin/bash
set -e

YML=$(find services/gateway-service/src/main/resources -iname "application.yml" -o -iname "application.yaml" | head -1)

if [ -z "$YML" ]; then
  echo "Could not find application.yml in gateway-service"
  exit 1
fi

echo "Found: $YML"
cp "$YML" "$YML.bak"
echo "Backup saved to $YML.bak"

cat >> "$YML" <<'EOF'

        - id: frontend
          uri: ${FRONTEND_SERVICE_URL:http://frontend.railway.internal:80}
          predicates:
            - Path=/**
EOF

echo "Appended frontend catch-all route to $YML"
echo ""
echo "--- Review the routes section below ---"
grep -A 100 "routes:" "$YML"
