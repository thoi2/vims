#!/bin/bash
set -e

INTERNAL_IP=$(hostname -i | awk '{print $1}')

CONF_FILE=/etc/turnserver.conf

# readonly가 아닐 경우에만 변경 (ro면 복사해서 사용)
if [ ! -w "$CONF_FILE" ]; then
  cp "$CONF_FILE" /tmp/turnserver.conf
  CONF_FILE=/tmp/turnserver.conf
fi

if grep -q '^external-ip=' "$CONF_FILE"; then
  sed -i "s|^external-ip=.*|external-ip=43.202.40.133/$INTERNAL_IP|" "$CONF_FILE"
else
  echo "external-ip=43.202.40.133/$INTERNAL_IP" >> "$CONF_FILE"
fi

exec turnserver -c "$CONF_FILE" --no-cli
