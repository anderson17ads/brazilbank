#!/bin/sh
# Starts Redis with redis.conf, adding the password of the API's user (REDIS_PASSWORD) to the end of its line.
# Redis reads the configuration from standard input ("-"): the password never goes in an argument, which anyone on
# the machine would see with ps, nor in a file. printf is part of the shell, not another program with arguments.
# Arguments of this script go to redis-server (e.g. --maxmemory 64mb).
set -eu
: "${REDIS_PASSWORD:?Set REDIS_PASSWORD}"

while IFS= read -r line || [ -n "$line" ]; do
    case "$line" in
        "user brazilbank "*) printf '%s >%s\n' "$line" "$REDIS_PASSWORD" ;;
        *) printf '%s\n' "$line" ;;
    esac
done < /usr/local/etc/redis/redis.conf | exec redis-server - "$@"
