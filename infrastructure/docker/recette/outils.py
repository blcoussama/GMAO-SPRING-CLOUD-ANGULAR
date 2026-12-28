"""Outils communs aux scénarios : connexion comme dans l'interface, appels à la Gateway, contrôles.

Les scénarios créent leurs propres données (préfixe RECETTE) et n'affichent ni mot de passe ni jeton.
"""
import base64
import datetime
import hashlib
import html
import http.cookiejar
import json
import os
import re
import secrets
import socket
import struct
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

PASSERELLE = "http://api-gateway:8080"
# Keycloak écrit son adresse publique dans ses pages ; dans Docker, il se joint par son nom
KEYCLOAK_PUBLIC, KEYCLOAK = "http://localhost:8180", "http://keycloak:8180"
OPENID = KEYCLOAK + "/realms/gmao/protocol/openid-connect"
INTERFACE = "http://localhost:4200/"
COURRIER = "http://mailpit:8025/api/v1/messages?limit=200"

erreurs = 0
total = 0


def verifier(libelle, obtenu, attendu=True):
    global erreurs, total
    total += 1
    if obtenu == attendu:
        print(f"  OK     {libelle}")
    else:
        erreurs += 1
        print(f"  ECHEC  {libelle} : obtenu {obtenu}, attendu {attendu}")


def etape(titre):
    print(f"\n{titre}")


class SansRedirection(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


def demander_jeton(donnees):
    with urllib.request.urlopen(OPENID + "/token", urllib.parse.urlencode(donnees).encode(), timeout=20) as reponse:
        return json.load(reponse)["access_token"]


def connecter(compte):
    """Même parcours que l'interface : code d'autorisation avec PKCE."""
    politique = http.cookiejar.DefaultCookiePolicy(secure_protocols=("https", "http"))
    navigateur = urllib.request.build_opener(
        urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar(politique)), SansRedirection)
    verificateur = secrets.token_urlsafe(48)
    empreinte = hashlib.sha256(verificateur.encode()).digest()
    defi = base64.urlsafe_b64encode(empreinte).rstrip(b"=").decode()
    page = navigateur.open(OPENID + "/auth?" + urllib.parse.urlencode({
        "client_id": "gmao-front", "redirect_uri": INTERFACE, "response_type": "code", "scope": "openid",
        "code_challenge": defi, "code_challenge_method": "S256"}), timeout=20).read().decode()
    formulaire = html.unescape(re.search(r'<form[^>]*action="([^"]+)"', page).group(1))
    identifiants = urllib.parse.urlencode(
        {"username": compte, "password": os.environ[f"DEMO_{compte.upper()}_PASSWORD"]}).encode()
    try:
        navigateur.open(formulaire.replace(KEYCLOAK_PUBLIC, KEYCLOAK), identifiants, timeout=20)
        raise SystemExit(f"Connexion refusée pour {compte}")
    except urllib.error.HTTPError as reponse:
        if reponse.code != 302:
            raise SystemExit(f"Connexion de {compte} : statut {reponse.code}") from None
        adresse = urllib.parse.urlparse(reponse.headers["Location"])
    return demander_jeton({"grant_type": "authorization_code", "client_id": "gmao-front",
                           "code": urllib.parse.parse_qs(adresse.query)["code"][0],
                           "redirect_uri": INTERFACE, "code_verifier": verificateur})


def ouvrir_websocket(utilisateur, origine):
    """Ouvre le WebSocket des notifications ; renvoie le statut HTTP et la commande STOMP reçue."""
    adresse = urllib.parse.urlparse(PASSERELLE)
    with socket.create_connection((adresse.hostname, adresse.port), timeout=10) as lien:
        cle = base64.b64encode(secrets.token_bytes(16)).decode()
        lien.sendall((f"GET /ws/notifications HTTP/1.1\r\nHost: {adresse.netloc}\r\nOrigin: {origine}\r\n"
                      "Connection: Upgrade\r\nUpgrade: websocket\r\nSec-WebSocket-Version: 13\r\n"
                      f"Sec-WebSocket-Key: {cle}\r\n\r\n").encode())
        flux = lien.makefile("rb")
        statut = int(flux.readline().split()[1])
        if statut != 101:
            return statut, None
        while flux.readline().strip():
            pass
        trame = f"CONNECT\naccept-version:1.2\nAuthorization:Bearer {utilisateur.jeton}\n\n\0".encode()
        masque = secrets.token_bytes(4)
        lien.sendall(struct.pack("!BBH", 0x81, 0x80 | 126, len(trame)) + masque
                     + bytes(octet ^ masque[i % 4] for i, octet in enumerate(trame)))
        flux.read(2)
        return statut, flux.readline().decode().strip()


class Utilisateur:
    def __init__(self, compte):
        self.jeton = connecter(compte)
        contenu = self.jeton.split(".")[1]
        self.id = json.loads(base64.urlsafe_b64decode(contenu + "=" * (-len(contenu) % 4)))["sub"]

    def appeler(self, methode, chemin, corps=None):
        requete = urllib.request.Request(PASSERELLE + chemin, method=methode,
                                         data=None if corps is None else json.dumps(corps).encode(),
                                         headers={"Authorization": "Bearer " + self.jeton,
                                                  "Content-Type": "application/json"})
        try:
            with urllib.request.urlopen(requete, timeout=30) as reponse:
                contenu = reponse.read()
                return reponse.status, json.loads(contenu) if contenu else None
        except urllib.error.HTTPError as erreur:
            contenu = erreur.read()
            try:
                return erreur.code, json.loads(contenu)
            except ValueError:
                return erreur.code, None
        except OSError as erreur:
            return 0, str(erreur)

    def lire(self, chemin):
        return self.appeler("GET", chemin)[1]

    def faire(self, methode, chemin, corps=None, attendu=(200, 201, 202, 204)):
        statut, contenu = self.appeler(methode, chemin, corps)
        if statut not in attendu:
            raise SystemExit(f"{methode} {chemin} : statut {statut}, {contenu}")
        return contenu

    def telecharger(self, chemin):
        requete = urllib.request.Request(PASSERELLE + chemin, headers={"Authorization": "Bearer " + self.jeton})
        with urllib.request.urlopen(requete, timeout=30) as reponse:
            return reponse.read()

    def notifie(self, type_attendu, texte):
        page = self.lire("/api/notifications/moi?size=50") or {}
        return any(n["type"] == type_attendu and texte in n["message"] for n in page.get("content", []))


def attendre(condition, delai=40):
    """Les services s'échangent des événements : l'effet arrive un peu après l'action."""
    limite = time.time() + delai
    while time.time() < limite:
        try:
            if condition():
                return True
        except (KeyError, TypeError, IndexError):
            pass
        time.sleep(0.5)
    return False


def emails():
    with urllib.request.urlopen(COURRIER, timeout=10) as reponse:
        return [message["Snippet"] for message in json.load(reponse)["messages"]]


def conclure():
    print(f"\n{total - erreurs} contrôles conformes sur {total}")
    sys.exit(1 if erreurs else 0)
