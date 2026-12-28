"""Étape 13 de la recette : ce qui fonctionne encore quand le Stock Service est arrêté.

Lancé en trois phases par stock-arrete.sh : preparation, arret, reprise.
"""
import sys

from outils import Utilisateur, attendre, conclure, etape, verifier

phase, marque = sys.argv[1:]
code = "RECETTE-PANNE-" + marque
technicien, responsable = Utilisateur("technicien"), Utilisateur("responsable")


def equipement():
    return responsable.lire(f"/api/equipements?recherche={code}")["content"][0]


if phase == "preparation":
    magasinier = Utilisateur("magasinier")
    atelier = responsable.lire("/api/ateliers")[0]["id"]
    machine = responsable.faire("POST", "/api/equipements", {
        "code": code, "designation": "Machine de recette", "atelierId": atelier, "criticite": 2})["id"]
    fournisseur = magasinier.faire("POST", "/api/fournisseurs", {
        "raisonSociale": "Fournisseur de recette", "email": "fournisseur@exemple.com", "delaiMoyen": 2})["id"]
    piece = magasinier.faire("POST", "/api/pieces", {
        "reference": f"FILTRE-{marque}", "designation": "Filtre de recette", "unite": "pièce", "prixUnitaire": 50,
        "fournisseurId": fournisseur, "delaiAppro": 2, "stockMin": 0, "stockMax": 5, "emplacement": "R-02"})["id"]
    magasinier.faire("POST", "/api/mouvements", {
        "type": "CORRECTION_INVENTAIRE", "pieceId": piece, "quantitePhysiqueComptee": 5,
        "motif": "Stock initial de la recette"})
    responsable.faire("POST", f"/api/equipements/{machine}/nomenclature", {"pieceId": piece, "quantiteMontee": 1})
    print("Préparation faite : une machine et une pièce en stock")

elif phase == "arret":
    etape("13. Le Stock Service est arrêté")
    verifier("le stock ne répond plus", responsable.appeler("GET", "/api/pieces?size=1")[0], 503)
    ot = technicien.faire("POST", "/api/pannes", {
        "equipementId": equipement()["id"], "description": "Panne pendant l'arrêt du stock", "gravite": "MOYENNE",
        "avecArret": True})["ot"]
    verifier("panne signalée, OT créé", ot["statut"], "CREE")
    responsable.faire("PUT", f"/api/ot/{ot['id']}/planification", {"technicienIds": [technicien.id]})
    technicien.faire("PATCH", f"/api/ot/{ot['id']}/statut", {"statut": "EN_DIAGNOSTIC"})
    verifier("OT consulté et avancé", technicien.lire(f"/api/ot/{ot['id']}")["statut"], "EN_DIAGNOSTIC")
    proposees = technicien.lire(f"/api/ot/{ot['id']}/pieces-proposees")["pieces"]
    demande = technicien.faire("POST", f"/api/ot/{ot['id']}/besoins-pieces", {
        "lignes": [{"pieceId": p["pieceId"], "quantite": 1} for p in proposees]})
    verifier("demande de pièces mise en attente", demande["etat"], "EN_ATTENTE_ENVOI")
    conclure()

else:
    etape("13. Le Stock Service est revenu")
    ot = responsable.lire(f"/api/ot?equipementId={equipement()['id']}")["content"][0]["id"]
    verifier("demande relancée automatiquement", attendre(lambda: responsable.lire(
        f"/api/reservations?otId={ot}")["content"][0]["statut"] == "COMPLETE", 240))
    conclure()
