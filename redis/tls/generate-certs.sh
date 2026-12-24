#!/usr/bin/env sh
# Creates the certificates of the local Redis, which only accepts TLS connections:
#   ca.crt     the certificate authority: the API (and redis-cli) trust Redis because its certificate was signed by it
#   redis.crt  the certificate of Redis, valid for the names the API uses to reach it (brazilbank-redis, localhost)
#   redis.key  the private key of Redis
#
# Usage: redis/tls/generate-certs.sh [directory] [days]
#   directory  where to write them (default: this script's directory, which is not versioned)
#   days       how long they are valid (default: 825, the most browsers and many clients accept)
#
# The key of the authority is deleted at the end: nobody can sign another certificate with it, even a copy of this
# folder. A new certificate means running this script again (a new authority) and restarting Redis and the API.
# In production, the certificates come from the company's authority or from the cloud provider, not from here.
set -eu

# Git Bash on Windows would turn "/CN=..." into a Windows path
export MSYS_NO_PATHCONV=1

dir=${1:-$(dirname "$0")}
days=${2:-825}
cd "$dir"

openssl req -x509 -new -noenc -newkey rsa:2048 -sha256 -days "$days" \
    -subj "/CN=Brazil Bank local Redis CA" -keyout ca.key -out ca.crt 2>/dev/null

openssl req -new -noenc -newkey rsa:2048 -subj "/CN=brazilbank-redis" -keyout redis.key -out redis.csr 2>/dev/null

# The names the API checks against the certificate: a certificate for another name is refused
cat > redis.ext <<'EOF'
basicConstraints = CA:FALSE
keyUsage = digitalSignature, keyEncipherment
extendedKeyUsage = serverAuth
subjectAltName = DNS:brazilbank-redis, DNS:localhost, IP:127.0.0.1
EOF

openssl x509 -req -sha256 -days "$days" -in redis.csr -CA ca.crt -CAkey ca.key \
    -set_serial "0x$(openssl rand -hex 16)" -extfile redis.ext -out redis.crt 2>/dev/null

rm -f ca.key redis.csr redis.ext
# Readable by Redis inside the container, whose user is not the owner of the file on a Linux host
chmod 644 redis.key

echo "Created ca.crt, redis.crt and redis.key in $(pwd), valid for $days days"
