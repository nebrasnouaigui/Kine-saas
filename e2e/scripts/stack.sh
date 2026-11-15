#!/usr/bin/env bash
# Pile e2e LOCALE et JETABLE : PostgreSQL (Docker, port 55432) + back (profil demo, :8080) + front (ng serve avec proxy, :4200).
# Données FICTIVES uniquement. Les mots de passe ci-dessous n'ont aucune valeur (base locale jetable).
# Usage : bash e2e/scripts/stack.sh up | down | status
# ATTENTION : `down` arrête tout processus qui écoute sur les ports 8080 et 4200 de cette machine.
set -euo pipefail
RACINE="$(cd "$(dirname "$0")/../.." && pwd)"
RUN="$RACINE/e2e/.run"
PG_NAME=kine-e2e-pg
PG_PORT=55432
OWNER_PWD=owner-local-e2e
APP_PWD=app-local-e2e
JAR="$RACINE/backend/target/kine-backend-0.1.0-SNAPSHOT.jar"
export KINE_ENV=demo
export KINE_DB_URL="jdbc:postgresql://localhost:$PG_PORT/kine"
export KINE_DB_OWNER_USER=kine_owner KINE_DB_OWNER_PASSWORD=$OWNER_PWD
export KINE_DB_APP_USER=kine_app KINE_DB_APP_PASSWORD=$APP_PWD

attendre_http() { # url, délai max en secondes
  for _ in $(seq 1 "$2"); do curl -fs -o /dev/null "$1" && return 0; sleep 1; done
  echo "Timeout en attendant $1" >&2; return 1
}

tuer_port() { # tue le processus Windows qui écoute sur le port
  for pid in $(netstat -ano | grep -E ":$1 .*LISTENING" | awk '{print $5}' | sort -u); do
    taskkill //F //T //PID "$pid" >/dev/null 2>&1 || true
  done
}

down() {
  tuer_port 8080; tuer_port 4200
  docker rm -f $PG_NAME >/dev/null 2>&1 || true
}

up() {
  down; mkdir -p "$RUN"
  docker run -d --name $PG_NAME -p $PG_PORT:5432 -e POSTGRES_DB=kine -e POSTGRES_USER=kine_owner \
    -e POSTGRES_PASSWORD=$OWNER_PWD postgres:16-alpine >/dev/null
  for _ in $(seq 1 60); do docker exec $PG_NAME pg_isready -U kine_owner -d kine -h 127.0.0.1 >/dev/null 2>&1 && break; sleep 1; done
  sleep 3 # redémarrage interne de l'image postgres après initdb
  # même effet que deploy/init-roles.sh : rôle applicatif distinct du propriétaire du schéma
  docker exec $PG_NAME psql -v ON_ERROR_STOP=1 -U kine_owner -d kine -c \
    "CREATE ROLE kine_app LOGIN PASSWORD '$APP_PWD'; GRANT CONNECT ON DATABASE kine TO kine_app; GRANT USAGE ON SCHEMA public TO kine_app;" >/dev/null
  # Back, profil demo (cabinet A : kine@example.test / secretaire@example.test)
  SPRING_PROFILES_ACTIVE=demo nohup java -jar "$JAR" > "$RUN/back.log" 2>&1 &
  attendre_http http://localhost:8080/api/v1/config 120
  # Cabinet B (isolation) : commande d'onboarding officielle ; le mot de passe temporaire est affiché une seule fois.
  # : le profil onboarding démarre aussi Tomcat, il ne doit pas entrer en conflit avec le back.
  SPRING_PROFILES_ACTIVE=onboarding java -jar "$JAR" --cabinet.nom="Cabinet B Fictif" \
    --kine.email=kine-b@example.test --kine.nom=Bravo --kine.prenom=Kine > "$RUN/onboarding-b.log" 2>&1 || true
  { grep -a "Mot de passe temporaire" "$RUN/onboarding-b.log" || true; } | sed 's/.* : //' | tr -d '\015' > "$RUN/cabinet-b-mdp-temporaire.txt"
  # Front : ng serve, configuration par défaut (PAS mock) + proxy /api -> :8080
  (cd "$RACINE/frontend" && nohup npx ng serve --proxy-config proxy.conf.json --host 127.0.0.1 --port 4200 > "$RUN/front.log" 2>&1 &)
  attendre_http http://127.0.0.1:4200/ 240
  attendre_http http://127.0.0.1:4200/api/v1/config 30
  echo "Pile prête : front http://127.0.0.1:4200  back http://localhost:8080  postgres localhost:$PG_PORT"
}

status() {
  docker ps --filter name=$PG_NAME --format '{{.Names}} {{.Status}}'
  curl -s http://localhost:8080/api/v1/config; echo
  curl -s -o /dev/null -w "front %{http_code}\n" http://127.0.0.1:4200/
}

"${1:-status}"
