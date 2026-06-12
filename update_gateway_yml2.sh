#!/bin/bash
set -e

YML="services/gateway-service/src/main/resources/application.yml"

# Remove the bad trailing block (last 5 lines)
head -n -5 "$YML" > "$YML.tmp" && mv "$YML.tmp" "$YML"

echo "Removed bad trailing block. Tail of file now:"
tail -n 5 "$YML"
