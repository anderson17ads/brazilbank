#!/usr/bin/env sh
# Creates the certificates of the local mail server (Mailpit), which only accepts mail through STARTTLS, as a real
# one should: the API's and Alertmanager's passwords, and the password reset codes, never cross the network in
# plain text.
#   ca.crt       the certificate authority: the API and Alertmanager trust the mail server because its certificate
#                was signed by it
#   mailpit.crt  the certificate of the mail server, valid for the names it is reached by (brazilbank-mailpit inside
#                Docker, localhost from the API run with bootRun)
#   mailpit.key  the private key of the mail server
#
# Usage: mailpit/tls/generate-certs.sh [directory] [days]
#   directory  where to write them (default: this script's directory, which is not versioned)
#   days       how long they are valid (default: 825)
#
# As in redis/tls/generate-certs.sh, the key of the authority is deleted at the end: nobody can sign another
# certificate with it. A new certificate means running this script again and restarting Mailpit, the API and
# Alertmanager. In production the mail provider (SES, SendGrid...) has a certificate of a public authority.
set -eu

# Git Bash on Windows would turn "/CN=..." into a Windows path
export MSYS_NO_PATHCONV=1

dir=${1:-$(dirname "$0")}
days=${2:-825}
cd "$dir"

openssl req -x509 -new -noenc -newkey rsa:2048 -sha256 -days "$days" \
    -subj "/CN=Brazil Bank local mail CA" -keyout ca.key -out ca.crt 2>/dev/null

openssl req -new -noenc -newkey rsa:2048 -subj "/CN=brazilbank-mailpit" -keyout mailpit.key -out mailpit.csr \
    2>/dev/null

# The names the clients check against the certificate: a certificate for another name is refused
cat > mailpit.ext <<'EOF'
basicConstraints = CA:FALSE
keyUsage = digitalSignature, keyEncipherment
extendedKeyUsage = serverAuth
subjectAltName = DNS:brazilbank-mailpit, DNS:localhost, IP:127.0.0.1
EOF

openssl x509 -req -sha256 -days "$days" -in mailpit.csr -CA ca.crt -CAkey ca.key \
    -set_serial "0x$(openssl rand -hex 16)" -extfile mailpit.ext -out mailpit.crt 2>/dev/null

rm -f ca.key mailpit.csr mailpit.ext
# Readable by Mailpit inside the container, whose user is not the owner of the file on a Linux host
chmod 644 mailpit.key

echo "Created ca.crt, mailpit.crt and mailpit.key in $(pwd), valid for $days days"
