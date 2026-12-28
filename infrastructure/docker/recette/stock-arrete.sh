#!/bin/sh
# Étape 13 de la recette : arrête le Stock Service, contrôle ce qui fonctionne encore, puis le redémarre.
# Lancement : infrastructure/docker/recette/stock-arrete.sh (environ deux minutes)
set -eu
cd "$(dirname "$0")/.."
marque=$(date +%s)

jouer() {
  docker compose run --rm --no-deps recette python -u /recette/stock_arrete.py "$1" "$marque"
}

jouer preparation
# Quoi qu'il arrive, le service est redémarré
trap 'docker compose start stock-service' EXIT
docker compose stop stock-service
jouer arret
docker compose start stock-service
trap - EXIT
jouer reprise
