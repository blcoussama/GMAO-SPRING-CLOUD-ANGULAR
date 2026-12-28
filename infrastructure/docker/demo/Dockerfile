# Client PostgreSQL et Python : génère puis charge le jeu de données de démonstration
FROM postgres:17-alpine
RUN apk add --no-cache python3 tzdata
COPY generer.py charger.sh /demo/
ENTRYPOINT ["sh", "/demo/charger.sh"]
