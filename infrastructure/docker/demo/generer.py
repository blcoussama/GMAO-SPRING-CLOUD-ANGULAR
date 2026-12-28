"""Jeu de données de démonstration : écrit sur la sortie standard le SQL qui remplit les bases.

Une année d'activité est simulée dans l'ordre du temps : pannes, demandes de pièces, ruptures, commandes et réceptions.
Tout en découle, donc les bases sont cohérentes entre elles : mêmes identifiants, mêmes quantités, mêmes dates.
Les dates sont calculées par rapport à aujourd'hui ; le tirage est fixe, donc deux chargements se ressemblent beaucoup.
Les derniers jours montrent chaque situation prévue par l'application (statuts d'OT, d'achat, de stock…).
Données fictives. Usage : generer.py <technicien> <responsable> <magasinier> <admin> (identifiants Keycloak)
"""
import heapq
import random
import sys
import uuid
from collections import defaultdict
from datetime import datetime, timedelta, timezone
from zoneinfo import ZoneInfo

TECHNICIEN, RESPONSABLE, MAGASINIER, ADMIN = sys.argv[1:5]
MAROC = ZoneInfo("Africa/Casablanca")
MAINTENANT = datetime.now(timezone.utc).replace(microsecond=0)
DEBUT = MAINTENANT - timedelta(days=425)
PREMIER_ID = 1001  # laisse les premiers identifiants aux données déjà saisies
hasard = random.Random(2026)


def minutes(mini, maxi):
    return timedelta(minutes=hasard.randint(mini, maxi))


# --- Fournisseurs, pièces et équipements -------------------------------------------------------------------------

FOURNISSEURS = [("Roulements de l'Atlas", 3), ("Étanchéité Industrielle", 5), ("Transmission Plus", 7),
                ("Filtration du Nord", 4), ("Visserie Générale", 2), ("Électro Composants", 6),
                ("Moteurs et Réducteurs", 21), ("Automatismes Services", 10)]

# famille : (préfixe, désignation, fournisseur, prix mini, prix maxi, quantité par intervention, variantes)
FAMILLES = [
    ("ROUL", "Roulement à billes", 0, 45, 260, (1, 4), ["6203", "6204", "6206", "6207", "6208", "6209", "6305", "6306", "6307", "6308", "6309", "6310", "22210", "22212", "NU208", "NU210", "3206", "3208", "7205", "7207"]),
    ("JOINT", "Joint torique", 1, 4, 35, (2, 8), [f"{d} mm" for d in range(20, 100, 5) if d != 40]),
    ("GARN", "Garniture mécanique", 1, 450, 1800, (1, 1), [f"{d} mm" for d in range(18, 60, 3)]),
    ("COUR", "Courroie trapézoïdale", 2, 60, 320, (1, 3), [f"SPA {n}" for n in range(900, 2500, 100)]),
    ("CHAI", "Chaîne de transmission", 2, 180, 950, (1, 1), [f"{n}B" for n in ("06", "08", "10", "12", "16", "20", "24", "28")]),
    ("FILT", "Filtre à huile", 3, 35, 240, (1, 2), [f"FH-{n}" for n in range(10, 38, 2)]),
    ("FAIR", "Filtre à air", 3, 40, 380, (1, 2), [f"FA-{n}" for n in range(100, 220, 10)]),
    ("VIS", "Vis à tête hexagonale", 4, 1, 9, (6, 24), [f"M{d}x{l}" for d in (6, 8, 10, 12, 16) for l in (30, 50, 80)]),
    ("CAPT", "Capteur inductif", 5, 120, 640, (1, 1), [f"{t} {d}" for t in ("PNP", "NPN") for d in ("M8", "M12", "M18", "M30", "M40")]),
    ("CONT", "Contacteur", 5, 150, 900, (1, 1), [f"{a} A" for a in (9, 12, 18, 25, 32, 40, 50, 65, 80, 95)]),
    ("FUS", "Fusible", 5, 6, 48, (1, 3), [f"{a} A gG" for a in (2, 4, 6, 10, 16, 20, 25, 32, 50, 63)]),
    ("ELEC", "Électrovanne", 7, 380, 2200, (1, 1), [f"{v} DN{d}" for v in ("24 V", "230 V") for d in (10, 15, 20, 25, 32)]),
    ("VERI", "Vérin pneumatique", 7, 420, 2600, (1, 1), [f"Ø{d}" for d in (25, 32, 40, 50, 63, 80, 100, 125)]),
    ("ACCO", "Accouplement élastique", 2, 700, 2800, (1, 1), [f"T{n}" for n in (28, 38, 48, 60, 75, 90)]),
    ("MOT", "Moteur électrique", 6, 6500, 24000, (1, 1), [f"{p} kW" for p in (4, 5.5, 7.5, 11, 15, 18.5, 22, 30)]),
    ("RED", "Réducteur", 6, 9000, 32000, (1, 1), [f"i={n}" for n in (10, 15, 20, 25, 30, 40)]),
    ("CARTE", "Carte électronique", 7, 1800, 8500, (1, 1), [f"série {n}" for n in range(1, 9)]),
]


class Piece:
    def __init__(self, reference, designation, fournisseur, prix, delai, lot, mini=None, maxi=None):
        self.id = PREMIER_ID + len(pieces)
        self.reference, self.designation, self.fournisseur = reference, designation, fournisseur
        self.prix, self.delai, self.lot = prix, delai, lot
        self.min = mini if mini is not None else lot[1] * 2
        self.max = maxi if maxi is not None else max(self.min + lot[1] * 4, 2)
        self.physique = 0
        self.en_commande = 0
        self.reservee = 0
        self.dormante = False
        self.verrouillee = False
        # Résultats du calcul mensuel, remplis à la fin de la simulation
        self.classe, self.criticite, self.dormance = "C", 3, "ACTIVE"
        pieces.append(self)


pieces = []
# Pièces du scénario de démonstration, montées sur la pompe P-102
roulement = Piece("ROUL-6205", "Roulement à billes 6205", 0, 80, 16, (1, 4), 4, 24)
garniture = Piece("GARN-32", "Garniture mécanique 32 mm", 1, 1200, 5, (1, 1), 1, 4)
joint = Piece("JOINT-40", "Joint torique 40 mm", 1, 10, 5, (2, 8), 5, 20)
for prefixe, nom, fournisseur, mini, maxi, lot, variantes in FAMILLES:
    for variante in variantes:
        prix = round(hasard.uniform(mini, maxi), 0 if mini >= 100 else 1)
        cher = prix > 4000
        Piece(f"{prefixe}-{variante}".replace(" ", "").upper(), f"{nom} {variante}", fournisseur, prix,
              max(1, FOURNISSEURS[fournisseur][1] + hasard.randint(-1, 4)), lot,
              1 if cher else None, 2 if cher else None)
pieces = pieces[:200]

# Sans aucune sortie depuis l'achat : dormantes, dont une montée sur un équipement critique (stock stratégique)
dormantes = hasard.sample([p for p in pieces[3:] if p.prix > 300], 12)
for piece in dormantes:
    piece.dormante = True
strategique = dormantes[0]

TYPES = [("P", "Pompe", 1, 14), ("C", "Convoyeur", 2, 12), ("T", "Tour à commande numérique", 3, 8),
         ("F", "Fraiseuse", 3, 6), ("K", "Compresseur", 4, 4), ("V", "Ventilateur", 4, 4), ("E", "Emballeuse", 2, 2)]
FABRICANTS = ["Fabricant A", "Fabricant B", "Fabricant C", "Fabricant D"]


class Equipement:
    def __init__(self, code, designation, atelier, criticite):
        self.id = PREMIER_ID + len(equipements)
        self.code, self.designation, self.atelier, self.criticite = code, designation, atelier, criticite
        self.nomenclature = {}
        equipements.append(self)


equipements = []
for prefixe, nom, atelier, nombre in TYPES:
    for i in range(nombre):
        Equipement(f"{prefixe}-{101 + i}", f"{nom} {'principale ' if prefixe == 'P' else ''}ligne {i + 1}", atelier,
                   hasard.choices((1, 2, 3), (25, 40, 35))[0])
pompe = next(e for e in equipements if e.code == "P-102")
pompe.criticite = 1
courantes = [p for p in pieces if not p.dormante and p.prix < 4000]
cheres = [p for p in pieces if not p.dormante and p.prix >= 4000]
pompe.nomenclature = {roulement: 2, garniture: 1, joint: 4}
autres = [e for e in equipements if e is not pompe]
# Chaque pièce qui sert est montée sur au moins deux équipements ; les plus courantes sur beaucoup plus
for piece in courantes + cheres:
    for equipement in hasard.sample(autres, 2):
        equipement.nomenclature[piece] = piece.lot[1]
for piece, nombre in ((roulement, 16), (joint, 12), (garniture, 6)):
    for equipement in hasard.sample(autres, nombre):
        equipement.nomenclature[piece] = piece.lot[1]
hasard.choice([e for e in equipements if e.criticite == 1 and e is not pompe]).nomenclature[strategique] = 1
for piece in dormantes[1:4]:
    hasard.choice([e for e in equipements if e.criticite == 3]).nomenclature[piece] = 1

# --- Simulation --------------------------------------------------------------------------------------------------

mouvements, demandes, commandes, ots = [], [], [], []
faits_stock = defaultdict(lambda: {"demandes": 0, "ruptures": 0, "consommation": 0, "sorties": 0, "valeur": None})
faits_achat = defaultdict(lambda: {"alertes": 0, "commandee": 0, "recue": 0})
en_attente = []
file = []
ordre = 0


def mois(date):
    return date.astimezone(MAROC).strftime("%Y-%m")


def planifier(date, action, *arguments):
    global ordre
    ordre += 1
    heapq.heappush(file, (date, ordre, action, arguments))


def bouger(date, piece, type_mouvement, variation, ot=None, commande=None, motif=None, auteur=MAGASINIER):
    piece.physique += variation
    assert piece.physique >= 0, (piece.reference, date)
    mouvements.append((date, piece, type_mouvement, variation, piece.physique, ot, commande, motif, auteur))
    fait = faits_stock[piece, mois(date)]
    fait["valeur"] = round(piece.physique * piece.prix, 2)
    if type_mouvement in ("SORTIE_OT", "RETOUR"):
        fait["consommation"] -= variation
        fait["sorties"] += type_mouvement == "SORTIE_OT"


class Demande:
    """Demande d'achat ; statut COMMANDEE dès qu'une commande la reprend."""

    def __init__(self, date, piece, quantite, ot=None, origine="ALERTE", statut="COMMANDEE", motif=None):
        self.date, self.piece, self.quantite, self.ot = date, piece, quantite, ot
        self.origine, self.statut, self.motif, self.commande = origine, statut, motif, None
        demandes.append(self)


class Commande:
    def __init__(self, date, lignes, livraison, statut="CONFIRMEE"):
        self.date, self.demandes, self.livraison, self.statut = date, lignes, livraison, statut
        self.reception, self.recue, self.motif = None, {}, None
        for demande in lignes:
            demande.commande = self
        commandes.append(self)


def reapprovisionner(date, piece, ot=None):
    """Même règle que le service Stock : disponible + en commande au niveau du seuil min, ou un OT bloqué."""
    attendu = piece.physique + piece.en_commande
    manque = sum(o.besoins[piece] for o in en_attente if piece in o.besoins)
    if attendu - manque > piece.min:
        return
    quantite = max(piece.max - attendu, manque - piece.en_commande)
    if quantite <= 0:
        return
    delai = timedelta(days=piece.delai) if ot is None else timedelta(hours=hasard.randint(20, 90))
    passee = date + minutes(20, 300)
    commande = Commande(passee, [Demande(passee - timedelta(minutes=15), piece, quantite, ot)], passee + delai)
    piece.en_commande += quantite
    faits_achat[piece, mois(date)]["alertes"] += 1
    faits_achat[piece, mois(commande.date)]["commandee"] += quantite
    planifier(commande.livraison, recevoir, commande)


def entrer(date, commande, piece, quantite):
    commande.recue[piece] = quantite
    piece.en_commande -= quantite
    faits_achat[piece, mois(date)]["recue"] += quantite
    bouger(date, piece, "ENTREE", quantite, commande=commande)


def recevoir(date, commande):
    commande.reception, commande.statut = date, "RECUE"
    for demande in commande.demandes:
        entrer(date, commande, demande.piece, demande.quantite)
    for ot in sorted(en_attente, key=lambda o: (o.priorite, o.declaration)):
        if all(piece.physique >= quantite for piece, quantite in ot.besoins.items()):
            en_attente.remove(ot)
            servir(date + minutes(1, 3), ot)


CAUSES = [("Roulement usé", "Roulement remplacé, graissage, essai de 15 minutes."),
          ("Fuite au joint", "Joint et garniture remplacés, contrôle de l'étanchéité."),
          ("Courroie détendue", "Courroie remplacée et tension réglée."),
          ("Surchauffe", "Filtre encrassé remplacé, circuit nettoyé."),
          ("Capteur défaillant", "Capteur remplacé et position réglée."),
          ("Vibrations anormales", "Fixations resserrées, pièces usées remplacées."),
          ("Défaut électrique", "Contacteur et fusibles remplacés, câblage vérifié.")]
ENTRETIEN = "Entretien trimestriel : contrôle, graissage et remplacement de la pièce d'usure"
CONSTAT = ("Usure normale, aucune anomalie", "Pièce d'usure remplacée, graissage, serrages contrôlés.")
PANNES = ["Bruit anormal", "Arrêt soudain", "Fuite visible", "Température trop élevée", "Vibrations",
          "Ne démarre plus", "Cadence en baisse", "Voyant de défaut allumé"]


class Ot:
    def __init__(self, declaration, equipement, besoins, gravite, avec_arret, preventif=False):
        self.id = PREMIER_ID + len(ots)
        self.declaration, self.equipement, self.besoins = declaration, equipement, besoins
        self.gravite, self.avec_arret = gravite, avec_arret
        self.priorite = max(1, equipement.criticite - 1) if gravite == "ELEVEE" else equipement.criticite
        self.preventif = preventif
        # Un OT préventif est planifié dès sa création
        self.etapes = [("PLANIFIE" if preventif else "CREE", declaration, RESPONSABLE)]
        self.demande = str(uuid.UUID(int=hasard.getrandbits(128), version=4))
        self.date_demande = None
        self.sorti = self.libere = False
        self.motif, self.renvoi = "Fausse alerte", None
        ots.append(self)

    def passer(self, statut, date, auteur=TECHNICIEN):
        if date <= MAINTENANT:
            self.etapes.append((statut, date, auteur))

    @property
    def statut(self):
        return self.etapes[-1][0]


def demander(date, ot):
    ot.date_demande = date
    if not ot.besoins:
        reparer(date, ot)
        return
    manquantes = [p for p, quantite in ot.besoins.items() if p.physique < quantite]
    for piece in ot.besoins:
        faits_stock[piece, mois(date)]["demandes"] += 1
        faits_stock[piece, mois(date)]["ruptures"] += piece in manquantes
    if not manquantes:
        servir(date, ot)
        return
    ot.passer("EN_ATTENTE_PIECE", date, None)
    en_attente.append(ot)
    for piece in manquantes:
        reapprovisionner(date, piece, ot)
        if piece.en_commande == 0:
            raise AssertionError("un OT attend une pièce que personne n'a commandée")


def servir(date, ot):
    for piece, quantite in ot.besoins.items():
        bouger(date, piece, "SORTIE_OT", -quantite, ot=ot)
        if quantite > 1 and hasard.random() < 0.06:
            planifier(date + minutes(5, 25), bouger, piece, "RETOUR", 1, ot, None, "Pièce non utilisée")
    ot.sorti = True
    for piece in ot.besoins:
        reapprovisionner(date, piece)
    reparer(date + minutes(10, 60), ot)


def reparer(date, ot):
    ot.passer("EN_REPARATION", date)
    fin = date + minutes(30, 300)
    ot.passer("TERMINE", fin)
    ot.passer("CLOTURE", fin + minutes(60, 2000), RESPONSABLE)


# Stock initial, acheté avant la période simulée
for piece in pieces:
    ancien = DEBUT - timedelta(days=hasard.randint(5, 40) + (330 if piece.dormante else 0))
    piece.physique = 0
    bouger(ancien, piece, "CORRECTION_INVENTAIRE", hasard.randint(2, 5) if piece.dormante else piece.max,
           motif="Stock initial")

for _ in range(1100):
    jour = DEBUT + timedelta(days=hasard.uniform(5, 424))
    declaration = jour.replace(hour=hasard.randint(6, 18), minute=hasard.randint(0, 59), second=0)
    equipement = hasard.choices(equipements, [4 - e.criticite + (e.id % 5) for e in equipements])[0]
    if declaration > MAINTENANT - timedelta(hours=30) or equipement is pompe:
        continue
    normales = [p for p in equipement.nomenclature if not p.dormante and p.prix < 4000]
    choisies = hasard.sample(normales, min(len(normales), hasard.choice((0, 1, 1, 2, 2, 3))))
    if hasard.random() < 0.08:
        choisies += hasard.sample(cheres_montees, 1) if (cheres_montees := [
            p for p in equipement.nomenclature if not p.dormante and p.prix >= 4000]) else []
    planifier(declaration, "ot", equipement, {p: hasard.randint(*p.lot) for p in choisies})


def inventorier(date, piece, ecart):
    if piece.physique + ecart > 0:
        bouger(date, piece, "CORRECTION_INVENTAIRE", ecart, motif="Écart constaté à l'inventaire trimestriel")
        reapprovisionner(date, piece)


for trimestre in range(4):
    for piece in hasard.sample(courantes, 5):
        planifier(DEBUT + timedelta(days=80 + 90 * trimestre), inventorier, piece, hasard.choice((-1, -1, 1)))


def sans_pieces_du_scenario(date, besoins):
    """Les derniers jours, aucun OT ne prend les pièces de la pompe P-102 : le scénario les trouve libres."""
    recent = date > MAINTENANT - timedelta(days=30)
    return {p: q for p, q in besoins.items() if not (recent and p in pompe.nomenclature)}


def entretenir(date, equipement, besoins, delai):
    """OT préventif, créé quelques jours avant l'intervention."""
    besoins = sans_pieces_du_scenario(date, besoins)
    ot = Ot(date, equipement, besoins, None, False, preventif=True)
    intervention = date + delai
    ot.passer("EN_DIAGNOSTIC", intervention)
    planifier(intervention + minutes(5, 20), demander, ot)


# Entretien trimestriel des équipements critiques ; le prochain est déjà planifié sur P-101
for equipement in [e for e in equipements if e.criticite == 1 and e is not pompe][:8]:
    entretien = min((p for p in equipement.nomenclature if not p.dormante), key=lambda p: p.prix)
    for trimestre in range(4):
        planifier(DEBUT + timedelta(days=60 + 90 * trimestre, hours=hasard.randint(0, 200)), entretenir, equipement,
                  {entretien: entretien.lot[0]}, timedelta(days=3))
planifier(MAINTENANT - timedelta(hours=2), entretenir, next(e for e in equipements if e.code == "P-101"), {},
          timedelta(days=3))

while file and file[0][0] <= MAINTENANT:
    date, _, action, arguments = heapq.heappop(file)
    if action != "ot":
        action(date, *arguments)
        continue
    equipement, besoins = arguments
    besoins = sans_pieces_du_scenario(date, besoins)
    if any(o.equipement is equipement and o.statut not in ("TERMINE", "CLOTURE", "ANNULE") for o in ots):
        continue
    ot = Ot(date, equipement, besoins, hasard.choices(("FAIBLE", "MOYENNE", "ELEVEE"), (3, 5, 2))[0],
            hasard.random() < 0.8)
    if hasard.random() < 0.03 and date < MAINTENANT - timedelta(days=3):
        ot.besoins = {}
        ot.passer("ANNULE", date + minutes(20, 200), RESPONSABLE)
        continue
    planifie = date + minutes(5, 60)
    diagnostic = planifie + minutes(10, 150)
    ot.passer("PLANIFIE", planifie, RESPONSABLE)
    ot.passer("EN_DIAGNOSTIC", diagnostic)
    if diagnostic <= MAINTENANT:
        planifier(diagnostic + minutes(15, 90), demander, ot)

# État de départ du scénario : un seul roulement 6205, et des joints juste au-dessus du seuil min
for piece, reste, mini, maxi in ((roulement, 1, 0, 4), (joint, 6, 5, 20)):
    piece.min, piece.max = mini, maxi
    if piece.physique != reste:
        bouger(MAINTENANT - timedelta(minutes=5), piece, "CORRECTION_INVENTAIRE", reste - piece.physique,
               motif="Écart constaté à l'inventaire")
    for commande in [c for c in commandes if c.demandes[0].piece is piece and c.reception is None]:
        commandes.remove(commande)
        demandes.remove(commande.demandes[0])
        piece.en_commande = 0
        faits_achat[piece, mois(commande.date)]["commandee"] -= commande.demandes[0].quantite
if garniture.physique == 0:
    bouger(MAINTENANT - timedelta(minutes=5), garniture, "CORRECTION_INVENTAIRE", 3, motif="Écart constaté à l'inventaire")

# --- Situations à montrer ----------------------------------------------------------------------------------------
# Chaque statut est présent au moins une fois, avec les mêmes écritures que si un utilisateur l'avait provoqué.

tirage = random.Random(7)
prises = set(pompe.nomenclature)


def il_y_a(heures):
    return MAINTENANT - timedelta(hours=heures)


def libre(piece, jours=4):
    """Aucun mouvement récent, rien en commande et aucun OT ouvert : la pièce peut servir d'exemple."""
    dernier = max(m[0] for m in mouvements if m[1] is piece)
    return (piece not in prises and not piece.dormante and piece.prix < 4000 and piece.en_commande == 0
            and dernier < MAINTENANT - timedelta(days=jours) and piece.physique > 0
            and not any(piece in ot.besoins and not ot.sorti and ot.statut != "ANNULE" for ot in ots))


def choisir(condition=lambda piece: True):
    piece = next(p for p in tirage.sample(courantes, len(courantes)) if libre(p) and condition(p))
    prises.add(piece)
    return piece


occupes = {o.equipement for o in ots if o.statut not in ("CLOTURE", "ANNULE")} | {pompe}


def choisir_equipement(condition=lambda piece: True):
    """Un équipement sans OT ouvert, et une pièce de sa nomenclature."""
    for equipement in tirage.sample(equipements, len(equipements)):
        for piece in equipement.nomenclature:
            if equipement not in occupes and libre(piece) and condition(piece):
                occupes.add(equipement)
                prises.add(piece)
                return equipement, piece
    raise AssertionError("aucun équipement libre pour cette situation")


def ouvrir(heures, equipement, besoins, etapes, gravite="MOYENNE", avec_arret=True):
    """etapes : (statut, heures écoulées) ; les pièces sont demandées une demi-heure après le diagnostic."""
    ot = Ot(il_y_a(heures), equipement, besoins, gravite, avec_arret)
    for statut, depuis in etapes:
        auteur = {"PLANIFIE": RESPONSABLE, "ANNULE": RESPONSABLE, "EN_ATTENTE_PIECE": None}.get(statut, TECHNICIEN)
        ot.passer(statut, il_y_a(depuis), auteur)
    if besoins:
        diagnostic = next(date for statut, date, _ in ot.etapes if statut == "EN_DIAGNOSTIC")
        attente = next((date for statut, date, _ in ot.etapes if statut == "EN_ATTENTE_PIECE"), None)
        ot.date_demande = attente or diagnostic + timedelta(minutes=30)
        for piece, quantite in besoins.items():
            faits_stock[piece, mois(ot.date_demande)]["demandes"] += 1
            faits_stock[piece, mois(ot.date_demande)]["ruptures"] += piece.physique < quantite
    return ot


def sortir(ot, heures):
    for piece, quantite in ot.besoins.items():
        bouger(il_y_a(heures), piece, "SORTIE_OT", -quantite, ot=ot)
    ot.sorti = True


def acheter(heures, piece, quantite, **details):
    """Demande ouverte ou commandée : la quantité est attendue au magasin."""
    demande = Demande(il_y_a(heures), piece, quantite, **details)
    piece.en_commande += quantite
    if demande.origine == "ALERTE":
        faits_achat[piece, mois(demande.date)]["alertes"] += 1
    return demande


def commander(heures, lignes, livraison, statut="CONFIRMEE"):
    for demande in lignes:
        demande.statut = "COMMANDEE"
        faits_achat[demande.piece, mois(il_y_a(heures))]["commandee"] += demande.quantite
    return Commande(il_y_a(heures), lignes, livraison, statut)


def au_seuil(piece):
    """La pièce vient d'atteindre son seuil min : c'est ce qui a déclenché l'alerte."""
    piece.min, piece.max = piece.physique, max(piece.max, piece.physique + piece.lot[1] * 2)
    return piece.max - piece.physique


# Ordres de travail : un par statut, et deux comptes rendus en attente
assez = lambda piece: piece.physique >= piece.min + 3
peu = lambda piece: piece.physique <= 6

machine, piece = choisir_equipement(peu)
bloque = ouvrir(52, machine, {piece: piece.physique + 1},
                (("PLANIFIE", 51.5), ("EN_DIAGNOSTIC", 51), ("EN_ATTENTE_PIECE", 50)), "ELEVEE")
commander(49, [acheter(50, piece, max(piece.max, 3), ot=bloque)], MAINTENANT + timedelta(days=1))
machine, piece = choisir_equipement(peu)
urgent = ouvrir(5, machine, {piece: piece.physique + 1},
                (("PLANIFIE", 4.6), ("EN_DIAGNOSTIC", 4), ("EN_ATTENTE_PIECE", 3)))
acheter(3, piece, max(piece.max, 3), ot=urgent, statut="CREEE")
machine, piece = choisir_equipement(assez)
renvoye = ouvrir(30, machine, {piece: 1}, (("PLANIFIE", 29.5), ("EN_DIAGNOSTIC", 29), ("EN_REPARATION", 28),
                                           ("TERMINE", 26)))
sortir(renvoye, 28.2)
renvoye.renvoi = "Précisez la cause : usure normale ou défaut de montage ?"
machine, piece = choisir_equipement(assez)
annule = ouvrir(28, machine, {piece: 1}, (("PLANIFIE", 27.5), ("EN_DIAGNOSTIC", 27), ("ANNULE", 25)), "FAIBLE",
                False)
annule.libere, annule.motif = True, "Doublon : panne déjà traitée"
machine, piece = choisir_equipement(assez)
a_valider = ouvrir(20, machine, {piece: 1}, (("PLANIFIE", 19.6), ("EN_DIAGNOSTIC", 19), ("EN_REPARATION", 18),
                                             ("TERMINE", 15)))
sortir(a_valider, 18.2)
machine, piece = choisir_equipement(assez)
sortir(ouvrir(9, machine, {piece: 1}, (("PLANIFIE", 8.7), ("EN_DIAGNOSTIC", 8), ("EN_REPARATION", 6.5))), 6.8)
machine, piece = choisir_equipement(assez)
ouvrir(3, machine, {piece: 1}, (("PLANIFIE", 2.6), ("EN_DIAGNOSTIC", 2)), avec_arret=False)
ouvrir(1.5, choisir_equipement()[0], {}, (("PLANIFIE", 1),), "FAIBLE", False)
ouvrir(0.4, choisir_equipement()[0], {}, (), "ELEVEE")

# Demandes d'achat : à valider, validées (même fournisseur, à regrouper), rejetée
piece = choisir(assez)
acheter(7, piece, au_seuil(piece), statut="CREEE")
piece = choisir(assez)
jumelle = choisir(lambda p: assez(p) and p.fournisseur == piece.fournisseur)
acheter(26, piece, au_seuil(piece), statut="VALIDEE")
acheter(25, jumelle, 5, origine="MANUELLE", statut="VALIDEE")
Demande(il_y_a(100), choisir(assez), 20, origine="MANUELLE", statut="REJETEE", motif="Stock suffisant pour six mois")

# Commandes : envoyée, en retard, reçue en partie, annulée
acheteur = lambda heures, piece, quantite: acheter(heures, piece, quantite, origine="MANUELLE")
commander(0.5, [acheteur(1, choisir(assez), 6)], None, "ENVOYEE")
en_retard = commander(290, [acheteur(291, choisir(assez), 8)], MAINTENANT - timedelta(days=2))
piece = choisir(assez)
partielle = commander(120, [acheteur(121, piece, 10)], MAINTENANT + timedelta(days=2), "PARTIELLEMENT_RECUE")
partielle.reception = il_y_a(22)
entrer(partielle.reception, partielle, piece, 6)
piece = choisir(assez)
annulee = commander(500, [acheteur(501, piece, 4)], MAINTENANT - timedelta(days=8), "ANNULEE")
piece.en_commande = 0
annulee.motif = "Pièce remplacée par une nouvelle référence"

# Pièces : décisions sur les dormantes, seuils verrouillés par le magasinier
decisions = []
for rang, (decision, type_mouvement, motif) in enumerate((
        ("MISE_AU_REBUT", "MISE_AU_REBUT", "Joint d'étanchéité durci, inutilisable"),
        ("RETOUR_FOURNISSEUR", "RETOUR_FOURNISSEUR", "Reprise acceptée par le fournisseur"),
        ("NE_PLUS_RACHETER", None, "Machine remplacée l'an dernier"),
        ("CONSERVER", None, "Révision générale prévue au printemps"))):
    piece = next(p for p in dormantes[4:] if p.physique > 1 and p not in prises)
    prises.add(piece)
    date = il_y_a(24 * (12 - rang))
    if type_mouvement:
        bouger(date, piece, type_mouvement, -1, motif=motif)
    elif decision == "NE_PLUS_RACHETER":
        piece.min = piece.max = 0
        piece.verrouillee = True
    decisions.append((piece, decision, motif, date, mouvements[-1] if type_mouvement else None))
choisir(assez).verrouillee = True

for piece in pompe.nomenclature:
    assert piece.physique > 0 and piece.en_commande == 0, f"{piece.reference} : stock ou commande inattendus"
    assert not any(piece in ot.besoins and not ot.sorti for ot in ots), f"{piece.reference} : attendue par un OT"

# --- Calcul mensuel --------------------------------------------------------------------------------------------------
# Classes et pièces dormantes du dernier calcul (mêmes règles que le Batch Service). Les seuils restent ceux saisis à la
# main : le premier calcul lancé pendant la démonstration les règle.

debut_du_mois = MAINTENANT.astimezone(MAROC).replace(day=1, hour=2, minute=0, second=0)
UN_AN = MAINTENANT - timedelta(days=365)
analyses = []
curseur = debut_du_mois
for _ in range(12):
    curseur = (curseur - timedelta(days=1)).replace(day=1)
    analyses.append(curseur.strftime("%Y-%m"))
consommee = {p: max(0, sum(faits_stock[p, m]["consommation"] for m in analyses if (p, m) in faits_stock)) * p.prix
             for p in pieces}
cumul, total = 0, sum(consommee.values())
for piece in sorted(pieces, key=lambda p: (-consommee[p], p.id)):
    montees = [e.criticite for e in equipements if piece in e.nomenclature]
    piece.criticite = min(montees, default=3)
    cumul += consommee[piece]
    part = 100 * cumul / total
    piece.classe = "C" if consommee[piece] == 0 or part > 95 else "A" if part <= 80 else "B"
    entree = min(m[0] for m in mouvements if m[1] is piece)
    sorties = [m[0] for m in mouvements if m[1] is piece and m[2] == "SORTIE_OT" and m[0] > UN_AN]
    if piece.physique > 0 and entree <= UN_AN:
        if not sorties:
            piece.dormance = "STRATEGIQUE" if montees and piece.criticite == 1 else "DORMANTE"
        elif len(sorties) <= 2:
            piece.dormance = "ROTATION_LENTE"
nb_dormantes = sum(p.dormance == "DORMANTE" for p in pieces)

# (déclenchement, auteur, date, période, statut, nouvelles pièces dormantes)
executions = []
date = debut_du_mois
for rang, nouvelles in enumerate((1, 0, 2, nb_dormantes - 3)):
    periode = (date - timedelta(days=1)).strftime("%Y-%m")
    if rang == 1:
        # Un service arrêté : le calcul automatique échoue, l'administrateur le relance le matin
        executions.append(("MANUEL", ADMIN, date + timedelta(hours=7, minutes=12), periode, "REUSSIE", nouvelles))
        executions.append(("PLANIFIE", None, date, periode, "ECHOUEE", None))
    else:
        executions.append(("PLANIFIE", None, date, periode, "REUSSIE", nouvelles))
    date = (date - timedelta(days=1)).replace(day=1)
executions = [e for e in reversed(executions) if e[2] <= MAINTENANT]

# Les numéros suivent les dates
for liste, date_de in ((ots, lambda o: o.declaration), (demandes, lambda d: d.date), (commandes, lambda c: c.date)):
    liste.sort(key=date_de)
    for rang, element in enumerate(liste):
        element.id = PREMIER_ID + rang

# --- Notifications des derniers jours --------------------------------------------------------------------------------


def numero(ot):
    return f"OT-{ot.id:04d}"


notifications = []


def notifier(destinataire, role, type_notification, message, date, urgente=False):
    if date <= MAINTENANT:
        lu = date < MAINTENANT - timedelta(hours=24)
        notifications.append((destinataire, role, type_notification, message, urgente,
                              "EMAIL" if urgente else "IN_APP", date, lu))


for ot in ots:
    if ot.declaration < MAINTENANT - timedelta(days=4):
        continue
    if not ot.preventif:
        notifier(RESPONSABLE, "RESP_MAINTENANCE", "PANNE_SIGNALEE", f"Panne signalée sur l'équipement "
                 f"{ot.equipement.code} (criticité {ot.equipement.criticite}) : {numero(ot)} créé.", ot.declaration,
                 ot.equipement.criticite == 1)
    for statut, date, _ in ot.etapes:
        if statut == "PLANIFIE":
            notifier(TECHNICIEN, None, "OT_AFFECTE", f"{numero(ot)} vous est affecté.", date)
        elif statut == "TERMINE":
            notifier(RESPONSABLE, "RESP_MAINTENANCE", "OT_A_VALIDER",
                     f"{numero(ot)} est terminé : son compte rendu attend votre validation.", date)
    if ot.besoins and ot.date_demande and ot.date_demande <= MAINTENANT:
        notifier(MAGASINIER, "MAGASINIER", "PIECES_A_PREPARER",
                 f"Des pièces sont à préparer pour l'ordre de travail n° {ot.id}.", ot.date_demande)
        if ot.sorti:
            notifier(TECHNICIEN, None, "PIECES_PRETES", f"{numero(ot)} : toutes vos pièces sont prêtes au magasin.",
                     ot.date_demande)
notifier(TECHNICIEN, None, "COMPTE_RENDU_RENVOYE",
         f"{numero(renvoye)} : compte rendu à corriger. {renvoye.renvoi}", il_y_a(24.5))
notifier(RESPONSABLE, "RESP_MAINTENANCE", "OT_ATTENTE_PIECE_PROLONGEE",
         f"{numero(bloque)} attend une pièce depuis plus de 24 heures.", il_y_a(25.5), True)
for demande in demandes:
    if demande.origine == "ALERTE" and demande.date > MAINTENANT - timedelta(days=4):
        notifier(MAGASINIER, "MAGASINIER", "DEMANDE_ACHAT_CREEE",
                 f"Demande d'achat urgente n° {demande.id} : un ordre de travail attend cette pièce." if demande.ot
                 else f"Nouvelle demande d'achat n° {demande.id} à valider.", demande.date, demande.ot is not None)
notifier(MAGASINIER, "MAGASINIER", "COMMANDE_EN_RETARD", f"CMD-{en_retard.id:04d} n'est pas entièrement reçue : "
         f"livraison prévue le {en_retard.livraison.astimezone(MAROC):%d/%m/%Y}.", il_y_a(20), True)
for _, _, date, _, statut, nouvelles in executions:
    if statut == "ECHOUEE":
        notifier(ADMIN, "ADMIN", "CALCUL_MENSUEL_ECHEC",
                 "Le calcul mensuel a échoué : les anciens seuils restent en place. Vous pouvez le relancer.", date,
                 True)
    elif nouvelles:
        notifier(MAGASINIER, "MAGASINIER", "PIECES_DORMANTES", f"Le calcul mensuel a trouvé {nouvelles} nouvelle(s) "
                 "pièce(s) dormante(s) : décidez de leur sort.", date)
notifications.sort(key=lambda n: n[6])

# --- Contrôle : aucune situation ne manque ---------------------------------------------------------------------------


def exiger(quoi, presents, attendus):
    manquants = set(attendus.split()) - set(presents)
    assert not manquants, f"{quoi} absents du jeu de données : {manquants}"


exiger("statuts d'OT", (o.statut for o in ots),
       "CREE PLANIFIE EN_DIAGNOSTIC EN_ATTENTE_PIECE EN_REPARATION TERMINE CLOTURE ANNULE")
exiger("statuts de demande", (d.statut for d in demandes), "CREEE VALIDEE REJETEE COMMANDEE")
exiger("statuts de commande", (c.statut for c in commandes), "ENVOYEE CONFIRMEE PARTIELLEMENT_RECUE RECUE ANNULEE")
exiger("types de mouvement", (m[2] for m in mouvements),
       "ENTREE SORTIE_OT RETOUR CORRECTION_INVENTAIRE RETOUR_FOURNISSEUR MISE_AU_REBUT")
exiger("classes ABC", (p.classe for p in pieces), "A B C")
exiger("états de dormance", (p.dormance for p in pieces), "ACTIVE ROTATION_LENTE DORMANTE STRATEGIQUE")

# --- Écriture du SQL ---------------------------------------------------------------------------------------------


def sql(valeur):
    if valeur is None:
        return "NULL"
    if isinstance(valeur, bool):
        return "TRUE" if valeur else "FALSE"
    if isinstance(valeur, (int, float)):
        return str(valeur)
    if isinstance(valeur, datetime):
        return f"'{valeur.isoformat()}'"
    return "'" + str(valeur).replace("'", "''") + "'"


def inserer(table, colonnes, lignes):
    lignes = list(lignes)
    for debut in range(0, len(lignes), 500):
        valeurs = ",\n".join("(" + ", ".join(sql(v) for v in ligne) + ")" for ligne in lignes[debut:debut + 500])
        print(f"INSERT INTO {table} ({colonnes}) VALUES\n{valeurs};")


def base(nom, *tables):
    """Chaque base est remplie dans une seule transaction ; les compteurs repartent après les données."""
    print(f"\\connect {nom}\nBEGIN;")
    yield
    for table in tables:
        print(f"SELECT setval(pg_get_serial_sequence('{table}', 'id'), (SELECT max(id) FROM {table}));")
    print("COMMIT;")


ouverts = [o for o in ots if o.statut not in ("CLOTURE", "ANNULE")]
en_panne = {o.equipement for o in ouverts if o.avec_arret and o.statut != "TERMINE"}

# Machines retirées de l'usine : gardées dans l'historique, absentes des calculs
archives = [(PREMIER_ID + len(equipements), "P-090", "Ancienne pompe de relevage", 1),
            (PREMIER_ID + len(equipements) + 1, "T-090", "Ancien tour manuel", 3)]

for _ in base("equipement_db", "equipement", "ligne_nomenclature", "historique_equipement"):
    inserer("equipement", "id, code, designation, atelier_id, fabricant, date_mise_en_service, criticite, statut",
            ((e.id, e.code, e.designation, e.atelier, hasard.choice(FABRICANTS),
              (DEBUT - timedelta(days=hasard.randint(300, 4000))).date().isoformat(), e.criticite,
              "EN_PANNE" if e in en_panne else "EN_SERVICE") for e in equipements))
    inserer("equipement", "id, code, designation, atelier_id, fabricant, date_mise_en_service, criticite, statut",
            ((i, code, nom, atelier, FABRICANTS[0], "2009-03-16", 3, "ARCHIVE")
             for i, code, nom, atelier in archives))
    inserer("historique_equipement", "equipement_id, action, utilisateur_id, date_action",
            ((i, action, RESPONSABLE, date) for i, *_ in archives
             for action, date in (("CREATION", DEBUT), ("ARCHIVAGE", DEBUT + timedelta(days=150)))))
    inserer("historique_equipement", "equipement_id, action, utilisateur_id, date_action",
            ((e.id, "CREATION", RESPONSABLE, DEBUT) for e in equipements))
    inserer("ligne_nomenclature", "equipement_id, piece_id, quantite_montee",
            ((e.id, p.id, q) for e in equipements for p, q in e.nomenclature.items()))
    inserer("ot_ouvert", "ot_id, equipement_id, avec_arret, termine",
            ((o.id, o.equipement.id, o.avec_arret, o.statut == "TERMINE") for o in ouverts))

reservations = []
for ot in ots:
    if ot.date_demande is None or ot.date_demande > MAINTENANT:
        continue
    for piece, quantite in ot.besoins.items():
        if ot.libere:
            reservations.append((piece.id, ot.id, ot.demande, ot.priorite, quantite, 0, 0, "LIBEREE",
                                 ot.date_demande, 0))
        elif ot.sorti:
            reservations.append((piece.id, ot.id, ot.demande, ot.priorite, quantite, quantite, quantite, "SORTIE",
                                 ot.date_demande, 0))
        else:
            reservee = min(quantite, piece.physique - piece.reservee)
            piece.reservee += reservee
            reservations.append((piece.id, ot.id, ot.demande, ot.priorite, quantite, reservee, 0,
                                 "COMPLETE" if reservee == quantite else "PARTIELLE", ot.date_demande, 0))

mouvements.sort(key=lambda m: m[0])
exiger("statuts de réservation", (r[7] for r in reservations), "PARTIELLE COMPLETE SORTIE LIBEREE")
for _ in base("stock_db", "piece", "stock", "mouvement", "reservation", "decision_dormance"):
    inserer("piece", "id, reference, designation, unite, prix_unitaire, fournisseur_id, delai_appro, classe_abc, "
                     "criticite, stock_min, stock_max, seuils_verrouilles, etat_dormance",
            ((p.id, p.reference, p.designation, "pièce", p.prix, PREMIER_ID + p.fournisseur, p.delai, p.classe,
              p.criticite, p.min, p.max, p.verrouillee, p.dormance) for p in pieces))
    inserer("stock", "piece_id, emplacement, quantite_physique, quantite_reservee, quantite_en_commande, version",
            ((p.id, f"{'ABCDEF'[p.fournisseur % 6]}-{p.id % 12 + 1:02d}-{p.id % 5 + 1}", p.physique, p.reservee,
              p.en_commande, 0) for p in pieces))
    inserer("mouvement", "id, piece_id, type, quantite, variation, quantite_physique_apres, ot_id, commande_id, motif, "
                         "utilisateur_id, date_mouvement",
            ((PREMIER_ID + rang, p.id, t, abs(v), v, apres, ot and ot.id, commande and commande.id, motif, auteur,
              date)
             for rang, (date, p, t, v, apres, ot, commande, motif, auteur) in enumerate(mouvements)))
    inserer("decision_dormance", "piece_id, decision, motif, auteur_id, date_decision, mouvement_id",
            ((p.id, decision, motif, MAGASINIER, date, mouvement and PREMIER_ID + mouvements.index(mouvement))
             for p, decision, motif, date, mouvement in decisions))
    inserer("reservation", "piece_id, ot_id, demande_id, priorite, quantite_demandee, quantite_reservee, "
                           "quantite_sortie, statut, date_demande, version", reservations)

for _ in base("maintenance_db", "panne", "ordre_travail", "historique_statut", "affectation", "besoin_piece",
              "compte_rendu"):
    inserer("panne", "id, equipement_id, description, gravite, avec_arret, date_declaration, declarant_id",
            ((o.id, o.equipement.id, hasard.choice(PANNES), o.gravite, o.avec_arret, o.declaration, TECHNICIEN)
             for o in ots if not o.preventif))
    inserer("ordre_travail", "id, type, panne_id, description, equipement_id, priorite, statut, reservation_partielle, "
                             "date_creation, date_cloture, version",
            ((o.id, "PREVENTIF" if o.preventif else "CORRECTIF", None if o.preventif else o.id,
              ENTRETIEN if o.preventif else None, o.equipement.id, o.priorite, o.statut, o.statut == "EN_ATTENTE_PIECE",
              o.declaration, o.etapes[-1][1] if o.statut == "CLOTURE" else None, 0) for o in ots))
    inserer("historique_statut", "ordre_travail_id, statut, date_debut, date_fin, utilisateur_id, commentaire, "
                                 "rappel_envoye",
            ((o.id, statut, date, o.etapes[i + 1][1] if i + 1 < len(o.etapes) else None,
              TECHNICIEN if statut == "CREE" else auteur, o.motif if statut == "ANNULE" else None,
              statut == "EN_ATTENTE_PIECE" and date < MAINTENANT - timedelta(hours=24))
             for o in ots for i, (statut, date, auteur) in enumerate(o.etapes)))
    inserer("affectation", "ordre_travail_id, technicien_id, date_affectation",
            ((o.id, TECHNICIEN, date) for o in ots for statut, date, _ in o.etapes if statut == "PLANIFIE"))
    inserer("besoin_piece", "ordre_travail_id, piece_id, quantite, demande_id, etat_envoi, date_demande",
            ((o.id, p.id, q, o.demande, "ENVOYEE", o.date_demande) for o in ots
             if o.date_demande and o.date_demande <= MAINTENANT for p, q in o.besoins.items()))
    comptes_rendus = []
    for ot in ots:
        fin = next((date for statut, date, _ in ot.etapes if statut == "TERMINE"), None)
        if fin:
            cause, actions = CONSTAT if ot.preventif else hasard.choice(CAUSES)
            comptes_rendus.append((ot.id, cause, actions, fin, TECHNICIEN, "VALIDE" if ot.statut == "CLOTURE"
                                   else "RENVOYE" if ot.renvoi else "A_VALIDER", ot.renvoi))
    inserer("compte_rendu", "ordre_travail_id, cause, actions, date_saisie, auteur_id, statut, commentaire_renvoi",
            comptes_rendus)

for _ in base("achat_db", "fournisseur", "demande_achat", "commande", "ligne_commande", "reception"):
    inserer("fournisseur", "id, raison_sociale, email, delai_moyen",
            ((PREMIER_ID + i, nom, f"contact{i + 1}@exemple.com", delai) for i, (nom, delai) in enumerate(FOURNISSEURS)))
    inserer("demande_achat", "id, piece_id, piece_ouverte_id, fournisseur_id, ot_id, quantite, prix_unitaire, "
                             "delai_appro_jours, urgente, origine, statut, motif_rejet, date_creation, auteur_id, "
                             "decideur_id, date_decision, commande_id, version",
            ((d.id, d.piece.id, d.piece.id if d.statut in ("CREEE", "VALIDEE") else None,
              PREMIER_ID + d.piece.fournisseur, d.ot and d.ot.id, d.quantite, d.piece.prix, d.piece.delai,
              d.ot is not None, d.origine, d.statut, d.motif, d.date, MAGASINIER if d.origine == "MANUELLE" else None,
              None if d.statut == "CREEE" else MAGASINIER,
              None if d.statut == "CREEE" else d.date + timedelta(minutes=10), d.commande and d.commande.id, 0)
             for d in demandes))
    inserer("commande", "id, fournisseur_id, statut, date_commande, auteur_id, date_livraison_prevue, motif_annulation, "
                        "annulateur_id, date_annulation, retard_signale, version",
            ((c.id, PREMIER_ID + c.demandes[0].piece.fournisseur, c.statut, c.date, MAGASINIER,
              c.livraison and c.livraison.astimezone(MAROC).date().isoformat(), c.motif, c.motif and MAGASINIER,
              c.motif and c.date + timedelta(days=3), c is en_retard, 0) for c in commandes))
    inserer("ligne_commande", "commande_id, piece_id, quantite, quantite_recue, prix_unitaire, delai_appro_jours, "
                              "demande_achat_id",
            ((c.id, d.piece.id, d.quantite, c.recue.get(d.piece, 0), d.piece.prix, d.piece.delai, d.id)
             for c in commandes for d in c.demandes))
    recues = [c for c in commandes if c.reception]
    inserer("reception", "id, commande_id, date_reception, auteur_id",
            ((c.id, c.id, c.reception, MAGASINIER) for c in recues))
    inserer("ligne_reception", "reception_id, piece_id, quantite_recue",
            ((c.id, piece.id, quantite) for c in recues for piece, quantite in c.recue.items()))

for _ in base("batch_db", "consommation_mensuelle", "execution_calcul"):
    inserer("consommation_mensuelle", "piece_id, mois, quantite, valeur, nb_sorties",
            ((p.id, m, f["consommation"], round(f["consommation"] * p.prix, 2), f["sorties"])
             for (p, m), f in faits_stock.items() if f["sorties"]))
    inserer("execution_calcul", "id, declenchement, auteur_id, periode, statut, date_debut, date_fin, message_erreur, "
                                "nouvelles_pieces_dormantes",
            ((PREMIER_ID + rang, declenchement, auteur, periode, statut, date, date + timedelta(seconds=7),
              "Equipement Service indisponible" if statut == "ECHOUEE" else None, nouvelles)
             for rang, (declenchement, auteur, date, periode, statut, nouvelles) in enumerate(executions)))
    inserer("execution_job", "execution_id, nom, statut, lus, ecrits, ignores",
            ((PREMIER_ID + rang, nom, "REUSSIE", len(pieces), len(pieces), 0)
             for rang, execution in enumerate(executions) if execution[4] == "REUSSIE"
             for nom in ("classificationAbcJob", "recalculSeuilsJob", "piecesDormantesJob", "envoiResultatsStock")))

for _ in base("notification_db", "notification"):
    inserer("notification", "destinataire_id, role, type, message, urgente, canal, date_envoi, lu", notifications)

ETAPES = {"CREE": 0, "PLANIFIE": 0, "EN_DIAGNOSTIC": 1, "EN_ATTENTE_PIECE": 2, "EN_REPARATION": 3}
NOMS = ("PRISE_EN_CHARGE", "DIAGNOSTIC", "ATTENTE_PIECE", "REPARATION")
for _ in base("analytics_db", "fait_stock", "fait_achat"):
    lignes = []
    for ot in ots:
        durees = [0, 0, 0, 0]
        for (statut, date, _), (_, suivante, _) in zip(ot.etapes, ot.etapes[1:]):
            if statut in ETAPES:
                durees[ETAPES[statut]] += int((suivante - date).total_seconds())
        fin = next((date for statut, date, _ in ot.etapes if statut == "TERMINE"), None)
        en_cours = ot.statut in ETAPES
        lignes.append((ot.id, ot.equipement.id, not ot.preventif, ot.avec_arret, ot.declaration, fin, ot.statut == "ANNULE",
                       NOMS[ETAPES[ot.statut]] if en_cours else None, ot.etapes[-1][1] if en_cours else None, *durees))
    inserer("fait_temps_arret", "ot_id, equipement_id, correctif, avec_arret, debut, fin, annule, etape, debut_etape, "
                                "prise_en_charge_s, diagnostic_s, attente_piece_s, reparation_s", lignes)
    inserer("technicien_ot", "ot_id, technicien_id",
            ((o.id, TECHNICIEN) for o in ots if any(statut == "PLANIFIE" for statut, _, _ in o.etapes)))
    inserer("fait_stock", "piece_id, mois, nb_demandes, nb_ruptures, quantite_consommee, valeur_stock",
            ((p.id, m, f["demandes"], f["ruptures"], f["consommation"], f["valeur"])
             for (p, m), f in faits_stock.items()))
    inserer("fait_achat", "piece_id, mois, nb_alertes, quantite_commandee, quantite_recue",
            ((p.id, m, f["alertes"], f["commandee"], f["recue"]) for (p, m), f in faits_achat.items()))

print(f"{len(equipements)} équipements, {len(pieces)} pièces, {len(ots)} OT dont {len(ouverts)} ouverts, "
      f"{len(mouvements)} mouvements, {len(commandes)} commandes, {len(notifications)} notifications", file=sys.stderr)
