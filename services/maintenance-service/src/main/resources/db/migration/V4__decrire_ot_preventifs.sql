-- OT préventif : aucune panne ne le décrit, il porte sa propre description
ALTER TABLE ordre_travail ADD COLUMN description VARCHAR(2000);

ALTER TABLE ordre_travail ADD CONSTRAINT ck_ot_origine
    CHECK ((type = 'CORRECTIF' AND panne_id IS NOT NULL) OR (type = 'PREVENTIF' AND description IS NOT NULL));
