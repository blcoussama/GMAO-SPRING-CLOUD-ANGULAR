"""Jeu de données de démonstration : écrit sur la sortie standard le SQL qui remplit les bases.

Une année d'activité est simulée dans l'ordre du temps : pannes, demandes de pièces, ruptures, commandes et réceptions.
Tout en découle, donc les bases sont cohérentes entre elles : mêmes identifiants, mêmes quantités, mêmes dates.
Les dates sont calculées par rapport à aujourd'hui ; le tirage est fixe, donc deux chargements se ressemblent beaucoup.
Données fictives. Usage : generer.py <technicien> <responsable> <magasinier> (identifiants Keycloak)
"""
import heapq
import random
import sys
import uuid
from collections import defaultdict
from datetime import datetime, timedelta, timezone
from zoneinfo import ZoneInfo

TECHNICIEN, RESPONSABLE, MAGASINIER = sys.argv[1:4]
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

mouvements, commandes, ots = [], [], []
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


class Commande:
    def __init__(self, date, piece, quantite, ot, delai):
        self.id = PREMIER_ID + len(commandes)
        self.date, self.piece, self.quantite, self.ot = date, piece, quantite, ot
        self.livraison = date + delai
        self.reception = None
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
    commande = Commande(date + minutes(20, 300), piece, quantite, ot, delai)
    piece.en_commande += quantite
    faits_achat[piece, mois(date)]["alertes"] += 1
    faits_achat[piece, mois(commande.date)]["commandee"] += quantite
    planifier(commande.livraison, recevoir, commande)


def recevoir(date, commande):
    commande.reception = date
    commande.piece.en_commande -= commande.quantite
    faits_achat[commande.piece, mois(date)]["recue"] += commande.quantite
    bouger(date, commande.piece, "ENTREE", commande.quantite, commande=commande)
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
        self.sorti = False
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
    bouger(ancien, piece, "CORRECTION_INVENTAIRE", hasard.randint(1, 4) if piece.dormante else piece.max,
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
# Des OT récents, encore ouverts aujourd'hui
for heures, code in ((26, "T-103"), (20, "C-104"), (9, "K-101"), (3, "F-102"), (1, "V-103"), (0.4, "C-107")):
    equipement = next(e for e in equipements if e.code == code)
    normales = [p for p in equipement.nomenclature if not p.dormante and p.prix < 4000][:1]
    planifier(MAINTENANT - timedelta(hours=heures), "ot", equipement, {p: p.lot[0] for p in normales})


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
    for commande in [c for c in commandes if c.piece is piece and c.reception is None]:
        commandes.remove(commande)
        piece.en_commande = 0
        faits_achat[piece, mois(commande.date)]["commandee"] -= commande.quantite
if garniture.physique == 0:
    bouger(MAINTENANT - timedelta(minutes=5), garniture, "CORRECTION_INVENTAIRE", 3, motif="Écart constaté à l'inventaire")

for piece in pompe.nomenclature:
    assert piece.physique > 0 and piece.en_commande == 0, f"{piece.reference} : stock ou commande inattendus"
    assert not any(piece in ot.besoins and not ot.sorti for ot in ots), f"{piece.reference} : attendue par un OT"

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

for _ in base("equipement_db", "equipement", "ligne_nomenclature", "historique_equipement"):
    inserer("equipement", "id, code, designation, atelier_id, fabricant, date_mise_en_service, criticite, statut",
            ((e.id, e.code, e.designation, e.atelier, hasard.choice(FABRICANTS),
              (DEBUT - timedelta(days=hasard.randint(300, 4000))).date().isoformat(), e.criticite,
              "EN_PANNE" if e in en_panne else "EN_SERVICE") for e in equipements))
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
        if ot.sorti:
            reservations.append((piece.id, ot.id, ot.demande, ot.priorite, quantite, quantite, quantite, "SORTIE",
                                 ot.date_demande, 0))
        else:
            reservee = min(quantite, piece.physique - piece.reservee)
            piece.reservee += reservee
            reservations.append((piece.id, ot.id, ot.demande, ot.priorite, quantite, reservee, 0,
                                 "COMPLETE" if reservee == quantite else "PARTIELLE", ot.date_demande, 0))

mouvements.sort(key=lambda m: m[0])
for _ in base("stock_db", "piece", "stock", "mouvement", "reservation"):
    inserer("piece", "id, reference, designation, unite, prix_unitaire, fournisseur_id, delai_appro, classe_abc, "
                     "criticite, stock_min, stock_max, seuils_verrouilles, etat_dormance",
            ((p.id, p.reference, p.designation, "pièce", p.prix, PREMIER_ID + p.fournisseur, p.delai, "C", 3, p.min,
              p.max, False, "ACTIVE") for p in pieces))
    inserer("stock", "piece_id, emplacement, quantite_physique, quantite_reservee, quantite_en_commande, version",
            ((p.id, f"{'ABCDEF'[p.fournisseur % 6]}-{p.id % 12 + 1:02d}-{p.id % 5 + 1}", p.physique, p.reservee,
              p.en_commande, 0) for p in pieces))
    inserer("mouvement", "piece_id, type, quantite, variation, quantite_physique_apres, ot_id, commande_id, motif, "
                         "utilisateur_id, date_mouvement",
            ((p.id, t, abs(v), v, apres, ot and ot.id, commande and commande.id, motif, auteur, date)
             for date, p, t, v, apres, ot, commande, motif, auteur in mouvements))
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
    inserer("historique_statut", "ordre_travail_id, statut, date_debut, date_fin, utilisateur_id, commentaire",
            ((o.id, statut, date, o.etapes[i + 1][1] if i + 1 < len(o.etapes) else None,
              TECHNICIEN if statut == "CREE" else auteur, "Fausse alerte" if statut == "ANNULE" else None)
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
            comptes_rendus.append((ot.id, cause, actions, fin, TECHNICIEN,
                                   "VALIDE" if ot.statut == "CLOTURE" else "A_VALIDER"))
    inserer("compte_rendu", "ordre_travail_id, cause, actions, date_saisie, auteur_id, statut", comptes_rendus)

for _ in base("achat_db", "fournisseur", "demande_achat", "commande", "ligne_commande", "reception"):
    inserer("fournisseur", "id, raison_sociale, email, delai_moyen",
            ((PREMIER_ID + i, nom, f"contact{i + 1}@exemple.com", delai) for i, (nom, delai) in enumerate(FOURNISSEURS)))
    inserer("demande_achat", "id, piece_id, fournisseur_id, ot_id, quantite, prix_unitaire, delai_appro_jours, urgente, "
                             "origine, statut, date_creation, decideur_id, date_decision, commande_id, version",
            ((c.id, c.piece.id, PREMIER_ID + c.piece.fournisseur, c.ot and c.ot.id, c.quantite, c.piece.prix,
              c.piece.delai, c.ot is not None, "ALERTE", "COMMANDEE", c.date - timedelta(minutes=15), MAGASINIER,
              c.date - timedelta(minutes=5), c.id, 0) for c in commandes))
    inserer("commande", "id, fournisseur_id, statut, date_commande, auteur_id, date_livraison_prevue, version",
            ((c.id, PREMIER_ID + c.piece.fournisseur, "RECUE" if c.reception else "CONFIRMEE", c.date, MAGASINIER,
              c.livraison.astimezone(MAROC).date().isoformat(), 0) for c in commandes))
    inserer("ligne_commande", "commande_id, piece_id, quantite, quantite_recue, prix_unitaire, delai_appro_jours, "
                              "demande_achat_id",
            ((c.id, c.piece.id, c.quantite, c.quantite if c.reception else 0, c.piece.prix, c.piece.delai, c.id)
             for c in commandes))
    recues = [c for c in commandes if c.reception]
    inserer("reception", "id, commande_id, date_reception, auteur_id",
            ((c.id, c.id, c.reception, MAGASINIER) for c in recues))
    inserer("ligne_reception", "reception_id, piece_id, quantite_recue", ((c.id, c.piece.id, c.quantite) for c in recues))

for _ in base("batch_db", "consommation_mensuelle"):
    inserer("consommation_mensuelle", "piece_id, mois, quantite, valeur, nb_sorties",
            ((p.id, m, f["consommation"], round(f["consommation"] * p.prix, 2), f["sorties"])
             for (p, m), f in faits_stock.items() if f["sorties"]))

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
      f"{len(mouvements)} mouvements, {len(commandes)} commandes", file=sys.stderr)
