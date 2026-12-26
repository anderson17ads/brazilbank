#!/usr/bin/env sh
# Creates the certificates of the API's management port (8081: health, metrics and the jobs of the operators), which
# only answers through TLS:
#   ca.crt          the certificate authority: Prometheus, the Docker healthcheck and the operators' curl trust the
#                   port because its certificate was signed by it
#   management.crt  the certificate of the port, valid for the names it is reached by (brazilbank-app inside Docker,
#                   host.docker.internal from Prometheus when the API runs with bootRun, localhost)
#   management.key  the private key of the port
#
# Usage: management/tls/generate-certs.sh [directory] [days]
#   directory  where to write them (default: this script's directory, which is not versioned)
#   days       how long they are valid (default: 825, the most browsers and many clients accept)
#
# As in redis/tls/generate-certs.sh, the key of the authority is deleted at the end: nobody can sign another
# certificate with it. A new certificate means running this script again and restarting the API and Prometheus.
# In production, the certificate comes from the company's authority or from the cloud provider, not from here.
set -eu

# Git Bash on Windows would turn "/CN=..." into a Windows path
export MSYS_NO_PATHCONV=1

dir=${1:-$(dirname "$0")}
days=${2:-825}
cd "$dir"

openssl req -x509 -new -noenc -newkey rsa:2048 -sha256 -days "$days" \
    -subj "/CN=Brazil Bank local management CA" -keyout ca.key -out ca.crt 2>/dev/null

openssl req -new -noenc -newkey rsa:2048 -subj "/CN=brazilbank-app" -keyout management.key -out management.csr \
    2>/dev/null

# The names the clients check against the certificate: a certificate for another name is refused
cat > management.ext <<'EOF'
basicConstraints = CA:FALSE
keyUsage = digitalSignature, keyEncipherment
extendedKeyUsage = serverAuth
subjectAltName = DNS:brazilbank-app, DNS:host.docker.internal, DNS:localhost, IP:127.0.0.1
EOF

openssl x509 -req -sha256 -days "$days" -in management.csr -CA ca.crt -CAkey ca.key \
    -set_serial "0x$(openssl rand -hex 16)" -extfile management.ext -out management.crt 2>/dev/null

rm -f ca.key management.csr management.ext
# Readable by the API inside the container, whose user is not the owner of the file on a Linux host
chmod 644 management.key

echo "Created ca.crt, management.crt and management.key in $(pwd), valid for $days days"
