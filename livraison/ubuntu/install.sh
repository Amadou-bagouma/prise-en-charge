#!/usr/bin/env bash
# =====================================================================
# Installe ou met a jour PECCNSS en service systemd sur Ubuntu.
# A lancer sur le serveur, dans le dossier ou vous avez copie :
#   peccnss.jar, peccnss.service, app.env.example, install.sh
#
#   sudo bash install.sh
#
# 1er lancement : installe Java 21, cree l'utilisateur et /opt/peccnss,
#                 prepare app.env puis s'arrete pour que vous mettiez le
#                 mot de passe de la base.
# Ensuite      : remplace le jar (l'ancien est garde en .bak) et redemarre.
# =====================================================================
set -euo pipefail

APP_DIR=/opt/peccnss
APP_USER=peccnss
SERVICE=peccnss
SRC="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

if [[ $EUID -ne 0 ]]; then
  echo "Ce script doit etre lance avec sudo." >&2
  exit 1
fi
if [[ ! -f "$SRC/peccnss.jar" ]]; then
  echo "peccnss.jar introuvable dans $SRC" >&2
  exit 1
fi

if ! java -version 2>&1 | grep -q 'version "2[1-9]'; then
  echo "==> Installation de Java 21"
  apt-get update
  apt-get install -y openjdk-21-jre-headless
fi

if ! id "$APP_USER" &>/dev/null; then
  echo "==> Creation de l'utilisateur systeme $APP_USER"
  useradd --system --no-create-home --shell /usr/sbin/nologin "$APP_USER"
fi
mkdir -p "$APP_DIR"
chown "$APP_USER":"$APP_USER" "$APP_DIR"

if [[ ! -f "$APP_DIR/app.env" ]]; then
  JWT_SECRET="$(openssl rand -base64 64 | tr -d '\n')"
  sed -e "s|__JWT_SECRET__|$JWT_SECRET|" "$SRC/app.env.example" > "$APP_DIR/app.env"
  chown root:"$APP_USER" "$APP_DIR/app.env"
  chmod 640 "$APP_DIR/app.env"
fi

echo "==> Installation du jar"
if [[ -f "$APP_DIR/peccnss.jar" ]]; then
  cp -p "$APP_DIR/peccnss.jar" "$APP_DIR/peccnss.jar.bak"
fi
install -o "$APP_USER" -g "$APP_USER" -m 640 "$SRC/peccnss.jar" "$APP_DIR/peccnss.jar"
install -m 644 "$SRC/peccnss.service" /etc/systemd/system/$SERVICE.service
systemctl daemon-reload
systemctl enable $SERVICE >/dev/null

if command -v ufw &>/dev/null && ufw status | grep -q 'Status: active'; then
  ufw allow 8080/tcp >/dev/null
fi

if grep -q '^SPRING_DATASOURCE_PASSWORD=A_REMPLIR' "$APP_DIR/app.env"; then
  echo
  echo "Mettez le mot de passe de l'utilisateur prisecharge :"
  echo "  sudo nano $APP_DIR/app.env"
  echo "puis relancez : sudo bash install.sh"
  exit 0
fi

echo "==> (Re)demarrage du service"
systemctl restart $SERVICE
echo "Demarrage en cours (30 a 60 s)."
echo "  Logs    : sudo tail -f /var/log/peccnss/peccnss.log"
echo "  Erreurs : sudo tail -f /var/log/peccnss/peccnss-erreurs.log"
echo "  Console : sudo journalctl -u $SERVICE -f"
echo "  Etat  : sudo systemctl status $SERVICE"
echo "  Acces : http://$(hostname -I | awk '{print $1}'):8080"
