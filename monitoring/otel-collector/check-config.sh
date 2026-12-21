#!/usr/bin/env bash
# Checks the collector configuration by starting the collector, as the CI does.
# "otelcol validate" alone is not enough: it checks the structure of the file, but not the OTTL conditions of the
# sampling rules, which are only compiled when the collector starts.
#
# Usage: monitoring/otel-collector/check-config.sh [config-dir]   (default: the directory of this script)
set -euo pipefail
IMAGE=otel/opentelemetry-collector-contrib:0.167.0
CONFIG_DIR=$(cd "${1:-$(dirname "$0")}" && pwd)
NAME=otel-collector-check-$$

docker run -d --name "$NAME" -v "$CONFIG_DIR:/etc/otelcol:ro" "$IMAGE" --config=/etc/otelcol/otel-collector.yml > /dev/null
trap 'docker rm -f "$NAME" > /dev/null' EXIT

for _ in $(seq 1 30); do
  if docker logs "$NAME" 2>&1 | grep -q "Everything is ready"; then
    echo "OK: the collector started with this configuration"
    exit 0
  fi
  if [ "$(docker inspect -f '{{.State.Running}}' "$NAME")" != true ]; then
    break
  fi
  sleep 1
done
docker logs "$NAME" 2>&1 | tail -5
echo "FAILED: the collector did not start with this configuration" >&2
exit 1
