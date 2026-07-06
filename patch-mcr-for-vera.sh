#!/bin/bash

JWTUTIL="./services/auth-service/src/main/java/com/mcr/rental/auth/security/JwtUtil.java"
AUTHCTRL="./services/auth-service/src/main/java/com/mcr/rental/auth/controller/AuthController.java"

echo "Patching JwtUtil.java..."
sed -i '' 's/public Claims getClaims(String token) {/public String generateServiceToken(String subject, Map<String, Object> claims) {\n        long oneYear = 365L * 24 * 60 * 60 * 1000;\n        return Jwts.builder()\n                .setSubject(subject)\n                .addClaims(claims)\n                .setIssuedAt(new Date())\n                .setExpiration(new Date(System.currentTimeMillis() + oneYear))\n                .signWith(secretKey, SignatureAlgorithm.HS256)\n                .compact();\n    }\n\n    public Claims getClaims(String token) {/' "$JWTUTIL"
echo "  ✓ JwtUtil.java patched"

echo "Patching AuthController.java..."
sed -i '' 's|// ── POST \/api\/auth\/admin\/verify-email|// ── POST /api/auth/admin/service-token ──────────────────────────────────\n    @PostMapping("/admin/service-token")\n    public ResponseEntity<?> generateServiceToken(@RequestBody Map<String, String> body) {\n        String secret = body.get("secret");\n        if (!System.getenv().getOrDefault("VERA_SERVICE_SECRET", "change-me").equals(secret)) {\n            return ResponseEntity.status(401).body(Map.of("error", "unauthorized"));\n        }\n        var claims = Map.<String, Object>of(\n            "roles", List.of("ADMIN", "SERVICE"),\n            "service", "vera"\n        );\n        String token = jwtUtil.generateServiceToken("vera-service", claims);\n        return ResponseEntity.ok(Map.of("token", token));\n    }\n\n    // ── POST /api/auth/admin/verify-email|' "$AUTHCTRL"
echo "  ✓ AuthController.java patched"

echo ""
echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
echo "Done. Next steps:"
echo "  1. Set VERA_SERVICE_SECRET env var in Railway for auth-service"
echo "  2. Deploy auth-service"
echo "  3. Call: curl -X POST https://drivemcr.com/api/auth/admin/service-token \\"
echo '         -H "Content-Type: application/json" \'
echo '         -d '"'"'{"secret":"YOUR_SECRET"}'"'"
echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
