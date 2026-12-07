#!/bin/sh
# Fills the .env variables into traefik.yml and starts Traefik (no command-line arguments).
set -eu

: "${ACME_EMAIL:?Set ACME_EMAIL in .env}"
: "${ACME_CA_SERVER:=https://acme-v02.api.letsencrypt.org/directory}"
: "${TRAEFIK_LOG_LEVEL:=INFO}"

mkdir -p /etc/traefik
sed -e "s|\${ACME_EMAIL}|${ACME_EMAIL}|g" \
    -e "s|\${ACME_CA_SERVER}|${ACME_CA_SERVER}|g" \
    -e "s|\${TRAEFIK_LOG_LEVEL}|${TRAEFIK_LOG_LEVEL}|g" \
    /config/traefik.yml > /etc/traefik/traefik.yml

exec traefik
