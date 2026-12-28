"""Scénario de recette, joué contre les services en marche par l'API Gateway.

Lancement, depuis infrastructure/docker : docker compose run --rm recette
Le script crée ses propres données (préfixe RECETTE) et n'affiche ni mot de passe ni jeton.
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


print("Connexion des quatre comptes de démonstration")
technicien, responsable, magasinier, admin = (
    Utilisateur(compte) for compte in ("technicien", "responsable", "magasinier", "admin"))
for service in ("equipements?size=1", "ot?size=1", "pieces?size=1", "demandes-achat?size=1", "notifications/moi?size=1",
                "batch/parametres", "analytics/stock?debut=2026-01&fin=2026-01"):
    if not attendre(lambda: admin.appeler("GET", f"/api/{service}")[0] == 200, 150):
        raise SystemExit(f"La Gateway ne joint pas /api/{service}")

etape("Préparation : une pompe critique, ses pièces et leur fournisseur")
marque = str(int(time.time()))
atelier = responsable.lire("/api/ateliers")[0]["id"]
code_pompe = "RECETTE-" + marque
pompe = responsable.faire("POST", "/api/equipements", {
    "code": code_pompe, "designation": "Pompe principale de recette", "atelierId": atelier, "criticite": 1})["id"]
fournisseur = magasinier.faire("POST", "/api/fournisseurs", {
    "raisonSociale": "Fournisseur de recette", "email": "fournisseur@exemple.com", "delaiMoyen": 2})["id"]


def creer_piece(reference, stock, seuil_min, seuil_max):
    piece = magasinier.faire("POST", "/api/pieces", {
        "reference": f"{reference}-{marque}", "designation": f"{reference} de recette", "unite": "pièce",
        "prixUnitaire": 80, "fournisseurId": fournisseur, "delaiAppro": 2, "stockMin": seuil_min,
        "stockMax": seuil_max, "emplacement": "R-01"})["id"]
    magasinier.faire("POST", "/api/mouvements", {
        "type": "CORRECTION_INVENTAIRE", "pieceId": piece, "quantitePhysiqueComptee": stock,
        "motif": "Stock initial de la recette"})
    return piece


roulement, garniture = creer_piece("ROULEMENT", 1, 0, 4), creer_piece("GARNITURE", 3, 0, 5)
for piece, quantite in ((roulement, 2), (garniture, 1)):
    responsable.faire("POST", f"/api/equipements/{pompe}/nomenclature",
                      {"pieceId": piece, "quantiteMontee": quantite})
print("  prête")

etape("1. Le technicien signale une panne avec arrêt")
signalement = technicien.faire("POST", "/api/pannes", {
    "equipementId": pompe, "description": "Bruit anormal puis arrêt", "gravite": "ELEVEE", "avecArret": True})
ot, numero = signalement["ot"]["id"], signalement["ot"]["numero"]
verifier("OT créé automatiquement, priorité 1", (signalement["ot"]["statut"], signalement["ot"]["priorite"]),
         ("CREE", 1))
verifier("équipement en panne", attendre(
    lambda: responsable.lire(f"/api/equipements/{pompe}")["statut"] == "EN_PANNE"))
verifier("responsable prévenu dans l'application", attendre(
    lambda: responsable.notifie("PANNE_SIGNALEE", numero)))
verifier("responsable prévenu par e-mail", attendre(lambda: any(numero in texte for texte in emails())))
statut, refus = technicien.appeler("POST", "/api/pannes", {
    "equipementId": pompe, "description": "Même panne", "gravite": "FAIBLE", "avecArret": True})
verifier("second signalement refusé, avec l'OT en cours", (statut, refus["code"], refus["details"]["numero"]),
         (409, "OT_DEJA_EN_COURS", numero))

etape("2. Le responsable planifie l'OT")
techniciens = responsable.lire("/api/techniciens")
verifier("annuaire des techniciens lu dans Keycloak", technicien.id in [t["id"] for t in techniciens])
verifier("un technicien ne voit pas l'OT avant d'y être affecté",
         technicien.appeler("GET", f"/api/ot/{ot}")[1]["code"], "OT_NON_AFFECTE")
responsable.faire("PUT", f"/api/ot/{ot}/planification", {"technicienIds": [technicien.id]})
verifier("technicien prévenu de son affectation", attendre(lambda: technicien.notifie("OT_AFFECTE", numero)))

etape("3. Le technicien demande les pièces de la nomenclature")
technicien.faire("PATCH", f"/api/ot/{ot}/statut", {"statut": "EN_DIAGNOSTIC"})
proposees = technicien.lire(f"/api/ot/{ot}/pieces-proposees")
verifier("pièces proposées par la nomenclature",
         {p["pieceId"]: p["quantiteMontee"] for p in proposees["pieces"]}, {roulement: 2, garniture: 1})
demande = technicien.faire("POST", f"/api/ot/{ot}/besoins-pieces", {
    "lignes": [{"pieceId": p["pieceId"], "quantite": p["quantiteMontee"]} for p in proposees["pieces"]]})
verifier("réservation partielle, OT en attente de pièce", (demande["etat"], demande["otStatut"]),
         ("PARTIELLE", "EN_ATTENTE_PIECE"))
verifier("réparation impossible tant qu'une pièce manque", technicien.appeler(
    "PATCH", f"/api/ot/{ot}/statut", {"statut": "EN_REPARATION"})[1]["code"], "PIECES_MANQUANTES")


def demandes_ouvertes():
    return magasinier.lire(f"/api/demandes-achat?pieceId={roulement}&statut=CREEE&statut=VALIDEE")["content"]


verifier("demande d'achat urgente créée", attendre(lambda: demandes_ouvertes()[0]["urgente"]))
achat = demandes_ouvertes()[0]
verifier("quantité proposée : seuil max − stock", (achat["quantite"], achat["otId"]), (4, ot))
verifier("magasinier prévenu de la préparation et de l'achat", attendre(
    lambda: magasinier.notifie("PIECES_A_PREPARER", str(ot))
    and magasinier.notifie("DEMANDE_ACHAT_CREEE", f"n° {achat['id']} ")))
verifier("quantité en commande connue du stock", attendre(
    lambda: magasinier.lire(f"/api/pieces/{roulement}")["quantiteEnCommande"] == 4))

etape("5. Le magasinier valide la demande et passe la commande")
magasinier.faire("PATCH", f"/api/demandes-achat/{achat['id']}", {"action": "VALIDER"})
commande = magasinier.faire("POST", "/api/commandes", {"demandeAchatIds": [achat["id"]]})
verifier("commande envoyée", commande["statut"], "ENVOYEE")
verifier("fournisseur simulé : livraison confirmée", attendre(
    lambda: magasinier.lire(f"/api/commandes/{commande['id']}")["dateLivraisonPrevue"] is not None))

etape("6. Le magasinier enregistre la réception")
magasinier.faire("POST", f"/api/commandes/{commande['id']}/receptions",
                 {"lignes": [{"pieceId": roulement, "quantiteRecue": 4}]})
verifier("entrée en stock, pièce réservée en priorité pour l'OT", attendre(
    lambda: (lambda p: (p["quantitePhysique"], p["quantiteReservee"], p["quantiteEnCommande"]))(
        magasinier.lire(f"/api/pieces/{roulement}")) == (5, 2, 0)))
verifier("technicien prévenu : pièces prêtes", attendre(lambda: technicien.notifie("PIECES_PRETES", numero)))

etape("7. Sortie des pièces, réparation et compte rendu")
reservations = magasinier.lire(f"/api/reservations?otId={ot}&aPreparer=true")["content"]
verifier("deux réservations à préparer", len(reservations), 2)
for reservation in reservations:
    magasinier.faire("POST", f"/api/reservations/{reservation['id']}/sorties",
                     {"quantite": reservation["quantiteReservee"]})
verifier("réparation autorisée", attendre(
    lambda: not technicien.lire(f"/api/ot/{ot}")["piecesManquantes"]))
technicien.faire("PATCH", f"/api/ot/{ot}/statut", {"statut": "EN_REPARATION"})
technicien.faire("PUT", f"/api/ot/{ot}/compte-rendu",
                 {"cause": "Roulement usé", "actions": "Roulements et garniture remplacés"})
technicien.faire("PATCH", f"/api/ot/{ot}/statut", {"statut": "TERMINE"})
verifier("équipement de nouveau en service", attendre(
    lambda: responsable.lire(f"/api/equipements/{pompe}")["statut"] == "EN_SERVICE"))
verifier("responsable prévenu du compte rendu à valider", attendre(
    lambda: responsable.notifie("OT_A_VALIDER", numero)))

etape("8. Le responsable valide le compte rendu")
cloture = responsable.faire("POST", f"/api/ot/{ot}/validation", {"decision": "VALIDER"})
verifier("OT clôturé", cloture["statut"], "CLOTURE")
verifier("chaque statut a ses dates", [h["statut"] for h in cloture["historique"]],
         ["CREE", "PLANIFIE", "EN_DIAGNOSTIC", "EN_ATTENTE_PIECE", "EN_REPARATION", "TERMINE", "CLOTURE"])
historique = responsable.lire(f"/api/equipements/{pompe}/pannes")
verifier("panne visible dans l'historique de l'équipement",
         (historique["disponible"], [p["otNumero"] for p in historique["pannes"]]), (True, [numero]))

etape("9. Temps d'arrêt de l'OT, décomposé par étape")
aujourd_hui = datetime.date.today()
periode = f"debut={aujourd_hui - datetime.timedelta(days=1)}&fin={aujourd_hui + datetime.timedelta(days=1)}"


def fait():
    mesures = responsable.lire(f"/api/analytics/temps-arret?{periode}&equipementId={pompe}")
    return next(o for o in mesures["ots"] if o["otId"] == ot)


verifier("OT mesuré jusqu'à sa remise en service", attendre(lambda: fait()["termine"]))
mesure = fait()
verifier("total égal à la somme des quatre étapes", mesure["totalMinutes"], sum(
    mesure[etape_ot + "Minutes"] for etape_ot in ("priseEnCharge", "diagnostic", "attentePiece", "reparation")))
mois = aujourd_hui.strftime("%Y-%m")
indicateurs = magasinier.lire(f"/api/analytics/stock?debut={mois}&fin={mois}")
verifier("rupture comptée, valeur du stock calculée",
         indicateurs["nbRuptures"] >= 1 and indicateurs["valeurStock"] > 0 and indicateurs["donneesAJour"])

etape("10. L'administrateur lance le calcul mensuel")
calcul = admin.faire("POST", "/api/batch/calcul-mensuel/lancer")


def execution():
    page = admin.lire("/api/batch/executions?size=50")["content"]
    return next(e for e in page if e["id"] == calcul["id"])


verifier("calcul terminé avec succès",
         attendre(lambda: execution()["statut"] != "EN_COURS", 120) and execution()["statut"], "REUSSIE")
verifier("trois jobs puis envoi au stock", [j["nom"] for j in execution()["jobs"]],
         ["classificationAbcJob", "recalculSeuilsJob", "piecesDormantesJob", "envoiResultatsStock"])
verifier("criticité de la pompe reportée sur ses pièces",
         magasinier.lire(f"/api/pieces/{roulement}")["criticite"], 1)
verifier("seuils gardés : moins de 3 mois d'historique", (lambda p: (p["stockMin"], p["stockMax"]))(
    magasinier.lire(f"/api/pieces/{roulement}")), (0, 4))

dormantes = magasinier.lire("/api/pieces?etatDormance=DORMANTE&size=100")["content"]
if dormantes:
    etape("11. Le magasinier décide du sort d'une pièce dormante")
    piece = next(p for p in dormantes if p["quantiteDisponible"] > 0)
    magasinier.faire("POST", f"/api/pieces/{piece['id']}/decision-dormance", {
        "decision": "MISE_AU_REBUT", "quantite": 1, "motif": "Pièce abîmée, constatée pendant la recette"})
    dernier = magasinier.lire(f"/api/mouvements?pieceId={piece['id']}&size=1")["content"][0]
    verifier("mouvement de mise au rebut enregistré", (dernier["type"], dernier["variation"]), ("MISE_AU_REBUT", -1))
else:
    print("\n11. Aucune pièce dormante : charger le jeu de données de démonstration pour jouer cette étape")

etape("Notifications en temps réel, comme dans un navigateur")
verifier("connexion refusée depuis un autre site", ouvrir_websocket(responsable, "http://autre-site")[0], 403)
verifier("connexion depuis l'interface, jeton accepté", ouvrir_websocket(responsable, INTERFACE.rstrip("/")),
         (101, "CONNECTED"))

etape("12. Droits : ce que chaque rôle ne peut pas faire")
verifier("technicien sans accès aux achats", [
    technicien.appeler("GET", chemin)[0] for chemin in ("/api/demandes-achat", "/api/commandes", "/api/fournisseurs")],
    [403, 403, 403])
verifier("calcul mensuel réservé à l'administrateur",
         magasinier.appeler("POST", "/api/batch/calcul-mensuel/lancer")[0], 403)
verifier("magasinier ne signale pas de panne", magasinier.appeler("POST", "/api/pannes", {
    "equipementId": pompe, "description": "x", "gravite": "FAIBLE", "avecArret": False})[0], 403)
verifier("responsable ne sort pas de pièces", responsable.appeler(
    "POST", f"/api/reservations/{reservations[0]['id']}/sorties", {"quantite": 1})[0], 403)
verifier("chemins internes fermés par la Gateway", admin.appeler("GET", "/internal/nomenclatures")[0], 404)

print(f"\n{total - erreurs} contrôles conformes sur {total}")
sys.exit(1 if erreurs else 0)
