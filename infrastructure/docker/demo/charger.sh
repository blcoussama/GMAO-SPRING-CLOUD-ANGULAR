#!/bin/sh
# Charge le jeu de données de démonstration, une seule fois. Les données déjà saisies sont gardées.
set -eu

if [ "$(psql -d equipement_db -Atc "SELECT count(*) FROM equipement WHERE code = 'P-102'")" != "0" ]; then
  echo "Jeu de données déjà chargé : rien à faire."
  exit 0
fi

# Les OT et les mouvements portent les vrais comptes de démonstration
compte() {
  psql -d keycloak_db -Atc "SELECT u.id FROM user_entity u JOIN realm r ON r.id = u.realm_id
                            WHERE r.name = 'gmao' AND u.username = '$1'"
}

python3 /demo/generer.py "$(compte technicien)" "$(compte responsable)" "$(compte magasinier)" \
  "$(compte admin)" > /tmp/demo.sql
psql -d postgres -q -v ON_ERROR_STOP=1 -o /dev/null -f /tmp/demo.sql
echo "Jeu de données chargé. L'administrateur peut lancer le calcul mensuel."
