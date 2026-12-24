#!/usr/bin/env bash
# 生成本地 Gitee API 模拟服务用的自签 CA 与服务端证书
set -e
ROOT="$(cd "$(dirname "$0")" && pwd)"
RUNTIME="$ROOT/.runtime"
mkdir -p "$RUNTIME/files"
cd "$RUNTIME"

openssl req -x509 -newkey rsa:2048 -nodes -keyout ca.key -out ca.crt -days 365 \
  -subj "/CN=QSC Local Test CA" -addext "basicConstraints=critical,CA:TRUE" \
  -addext "keyUsage=critical,keyCertSign,cRLSign" 2>/dev/null

openssl req -newkey rsa:2048 -nodes -keyout server.key -out server.csr \
  -subj "/CN=api.gitee.com" 2>/dev/null

cat > san.cnf << 'EOF'
[req]
distinguished_name = dn
[dn]
[v3_req]
subjectAltName = @alt_names
basicConstraints = CA:FALSE
keyUsage = digitalSignature, keyEncipherment
extendedKeyUsage = serverAuth
[alt_names]
DNS.1 = api.gitee.com
DNS.2 = gitee.com
IP.1 = 127.0.0.1
EOF

openssl x509 -req -in server.csr -CA ca.crt -CAkey ca.key -CAcreateserial \
  -out server.crt -days 365 -extfile san.cnf -extensions v3_req 2>/dev/null

echo "CA subject_hash_old (Android 系统证书文件名): $(openssl x509 -in ca.crt -noout -subject_hash_old)"
echo "CA cert: $RUNTIME/ca.crt"
echo "Server cert: $RUNTIME/server.crt"
