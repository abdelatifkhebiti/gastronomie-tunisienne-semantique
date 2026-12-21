# Gastronomie tunisienne — Base de connaissances sémantique & Web service

Mini-projet **Web sémantique** — Polytech Intl, classe BDIA3-TA — Enseignante : Mme Ahlem TAYACHI
Réalisé par : **KHEBITI Abdelatif** (monôme)

Le projet modélise la cuisine tunisienne (plats, ingrédients, épices, allergènes, gouvernorats, fêtes,
restaurants et chefs) en **RDF/Turtle** avec un vocabulaire **RDFS**. La base est enrichie par
**inférence** (raisonneur RDFS + règles métier Apache Jena), interrogée en **SPARQL**, et exposée par
un **web service REST Spring Boot** qui renvoie du JSON.

| Étape demandée | Où la trouver |
|---|---|
| 1. Vocabulaire RDFS (≥ 5 classes, ≥ 8 propriétés, subClassOf, subPropertyOf, domain/range, réutilisation) | [`src/main/resources/data/gastronomie-tn.ttl`](src/main/resources/data/gastronomie-tn.ttl) (partie 1) |
| 1.4 Schéma graphique | [`docs/schema-modele.png`](docs/schema-modele.png) (source Graphviz : `docs/schema-modele.dot`) |
| 2. Requêtes SPARQL (13) | [`src/main/resources/sparql/`](src/main/resources/sparql) |
| 3. Inférence (4 règles RDFS + 5 règles métier) et comparaison | [`src/main/resources/rules/regles-metier.rules`](src/main/resources/rules/regles-metier.rules), API `/api/inference/*` |
| 4. Web service REST (15 API JSON) | [`src/main/java/tn/polytech/gastro/`](src/main/java/tn/polytech/gastro) |

![Schéma du modèle](docs/schema-modele.png)

---

## 1. Lancer le projet

Prérequis : Java 17+ et Maven 3.6+ (mêmes versions que le projet modèle du cours : Spring Boot 3.1.4, Jena 4.10.0).

```bash
mvn spring-boot:run          # démarre le service sur http://localhost:8088
mvn test                     # 11 tests d'intégration des API
```

- Interface de démonstration : **http://localhost:8088**
- Index des API : http://localhost:8088/api

Au démarrage, le journal affiche : `924 triplets de base … 379 inférés`.

---

## 2. Vocabulaire RDFS

Espaces de noms : `gt:` = `http://www.semanticweb.tn/gastronomie/ontologie#` (vocabulaire),
`res:` = `http://www.semanticweb.tn/gastronomie/ressource/` (données).

**Vocabulaires réutilisés :** FOAF (`foaf:Person`, `foaf:Organization`, `foaf:name`),
Dublin Core (`dcterms:description`), WGS84 Geo (`geo:SpatialThing`, `geo:lat`, `geo:long`),
DBpedia (`rdfs:seeAlso dbr:Tunis_Governorate`…), XSD pour les types de données.

**30 classes**, dont les hiérarchies :

```
gt:Plat ─┬─ gt:PlatPrincipal          gt:Ingredient ─┬─ gt:IngredientAnimal ─┬─ gt:ChairAnimale ─┬─ gt:Viande
         ├─ gt:Entree ── gt:Soupe                    │                      │                  └─ gt:PoissonFruitDeMer
         ├─ gt:StreetFood                            │                      └─ gt:ProduitLaitier
         ├─ gt:Dessert ── gt:Patisserie              └─ gt:IngredientVegetal ── Legume, Legumineuse, Cereale,
         ├─ gt:PlatNonVegetarien (inférée)                                      Fruit, FruitACoque, Epice
         └─ gt:PlatEpice (inférée)
gt:Chef ⊑ foaf:Person     gt:Restaurant ⊑ foaf:Organization     gt:RestaurantDeTerroir ⊑ gt:Restaurant (inférée)
gt:Gouvernorat ⊑ gt:Region ⊑ geo:SpatialThing      gt:Ville ⊑ geo:SpatialThing      gt:Allergene   gt:Occasion
```

**22 propriétés**, toutes avec `rdfs:domain` et `rdfs:range`, dont 4 relations `rdfs:subPropertyOf` :

| Propriété | Domain → Range | Remarque |
|---|---|---|
| `gt:aIngredient` | Plat → Ingredient | super-propriété |
| `gt:aIngredientPrincipal` | Plat → Ingredient | ⊑ `gt:aIngredient` |
| `gt:aEpice` | Plat → Epice | ⊑ `gt:aIngredient` |
| `gt:travailleDans` / `gt:estChefExecutifDe` | Chef → Restaurant | `estChefExecutifDe` ⊑ `travailleDans` |
| `gt:specialite` / `gt:platSignature` | Chef → Plat | `platSignature` ⊑ `specialite` |
| `gt:origineRegion` | Plat → Gouvernorat | |
| `gt:consommeLors` | Plat → Occasion | |
| `gt:contientAllergene` | Ingredient → Allergene | |
| `gt:presenteAllergene` | Plat → Allergene | **inférée** (R6) |
| `gt:produitDans` | Ingredient → Region | |
| `gt:situeDans` | Restaurant → Ville | |
| `gt:villeDe` | Ville → Gouvernorat | |
| `gt:dansGouvernorat` | Restaurant → Gouvernorat | **inférée** (R8) |
| `gt:proposePlat` | Restaurant → Plat | |
| `gt:calories`, `gt:tempsPreparation`, `gt:niveauEpice` | Plat → xsd:integer | |
| `gt:note`, `gt:prixMoyen` | Restaurant → xsd:decimal | |
| `gt:anneesExperience` | Chef → xsd:integer | |

**Données :** 27 plats, 51 ingrédients, 6 allergènes, 7 occasions, 10 gouvernorats, 9 villes, 9 restaurants,
6 chefs. Les plats, ingrédients et régions sont réels ; **les restaurants et les chefs sont fictifs**
(données de démonstration).

---

## 3. Inférence

Le service construit au démarrage deux graphes : le **graphe de base** (fichier Turtle) et le
**graphe enrichi** = raisonneur RDFS de Jena (niveau *simple*, sans axiomes triviaux) **puis** règles
métier Jena appliquées par-dessus (elles profitent des déductions RDFS). Toutes les API acceptent
`?inference=false` pour interroger le graphe de base.

| Règle | Type | Exemple de déduction |
|---|---|---|
| **R1** subClassOf (rdfs9) | RDFS | `res:Makroudh a gt:Patisserie` ⇒ `a gt:Dessert`, `a gt:Plat` ; `res:Agneau a gt:Viande` ⇒ `a gt:ChairAnimale` |
| **R2** subPropertyOf (rdfs7) | RDFS | `res:Lablabi gt:aEpice res:Harissa` ⇒ `res:Lablabi gt:aIngredient res:Harissa` |
| **R3** domain (rdfs2) | RDFS | `res:NadiaJlassi gt:estChefExecutifDe …` ⇒ `res:NadiaJlassi a gt:Chef` (puis `foaf:Person` par R1) |
| **R4** range (rdfs3) | RDFS | `… gt:origineRegion res:Sfax` ⇒ `res:Sfax a gt:Gouvernorat` |
| **R5** plat non végétarien | métier | plat avec un ingrédient `gt:ChairAnimale` ⇒ `a gt:PlatNonVegetarien` |
| **R6** propagation des allergènes | métier | `aIngredient ?i` + `?i contientAllergene ?a` ⇒ `presenteAllergene ?a` |
| **R7** plat épicé | métier | `niveauEpice ≥ 3` ⇒ `a gt:PlatEpice` |
| **R8** chaîne de propriétés | métier | `situeDans ?v` + `?v villeDe ?g` ⇒ `dansGouvernorat ?g` |
| **R9** restaurant de terroir (règle chaînée sur R8) | métier | propose un plat de son propre gouvernorat ⇒ `a gt:RestaurantDeTerroir` |

**Volume :** 924 triplets de base → 1 224 après RDFS → 1 303 au total, soit **379 triplets inférés**
(voir `GET /api/inference/statistiques` et `GET /api/inference/triplets`).

### Comparaison avec / sans inférence (`GET /api/inference/comparaison`)

| Requête | Sans | Avec | Règles | Commentaire |
|---|---:|---:|---|---|
| Q1 Desserts | 3 | **7** | R1 | Les pâtisseries ne sont des desserts que par subClassOf. |
| Q3 Plats végétariens | 27 | **13** | R1, R2, R5 | Sans inférence, la négation ne trouve rien à exclure : **tous** les plats paraissent végétariens (résultat faux). |
| Q4 Plats à la harissa | 0 | **12** | R2 | La harissa est déclarée par `aEpice`, sous-propriété de `aIngredient`. |
| Q5 Plats épicés | 0 | **10** | R7 | La classe `PlatEpice` n'existe que par la règle. |
| Q6 Restaurants | 0 | **9** | R8, R3 | Gouvernorat déduit ; « La Corniche de Bizerte » n'est typé Restaurant que par `rdfs:domain`. |
| Q7 Chefs (`foaf:Person`) | 0 | **6** | R1, R2, R3 | `gt:Chef ⊑ foaf:Person` ; Nadia Jlassi n'a aucun `rdf:type` déclaré. |
| Q8 Plats avec gluten | 0 | **16** | R2, R6 | `presenteAllergene` est entièrement inférée. |
| Q9 Plats sans gluten | 27 | **11** | R2, R6 | Sans inférence on proposerait les 27 plats à un cœliaque : **erreur dangereuse évitée**. |
| Q10 Menu du Ramadan | 4 | **7** | R1 | Les chorbas (Soupe ⊑ Entrée) apparaissent dans le service « Entrée ». |

**Conclusion :** l'inférence rend les requêtes à la fois plus **simples** (on interroge `gt:Plat`,
`foaf:Person`, `gt:aIngredient` sans énumérer les sous-classes/sous-propriétés) et plus **justes**,
surtout pour les requêtes avec négation (`FILTER NOT EXISTS`) où l'absence de déductions donne des
réponses fausses plutôt que vides.

---

## 4. Requêtes SPARQL

| Fichier | Question métier | Notions SPARQL |
|---|---|---|
| `q01-plats.rq` | Catalogue filtré (type, région, calories max) | jointures, `GROUP_CONCAT`, filtres paramétrés, `EXISTS`, `COALESCE` |
| `q02-plat-detail.rq` | Fiche complète d'un plat | `OPTIONAL` multiples, `GROUP_CONCAT DISTINCT` |
| `q03-plats-vegetariens.rq` | Plats végétariens / végétaliens | négation `FILTER NOT EXISTS` |
| `q04-plats-par-ingredient.rq` | Plats contenant un ingrédient et son rôle | `OPTIONAL` + `BIND` + `COALESCE` |
| `q05-statistiques-regions.rq` | Statistiques par gouvernorat + plat le plus calorique | 2 sous-requêtes, `COUNT/AVG/MAX`, `GROUP BY`, `HAVING`, `ROUND` |
| `q06-restaurants.rq` | Restaurants par gouvernorat, note, prix | `BIND(EXISTS…)`, `COUNT`, filtres numériques |
| `q07-chefs.rq` | Chefs, restaurant et spécialités | réutilisation FOAF, sous-propriétés |
| `q08-plats-allergene.rq` | Plats contenant un allergène | propriété inférée |
| `q09-plats-sans-allergene.rq` | Menu sûr pour une personne allergique | négation sur propriété inférée |
| `q10-menu-occasion.rq` | Menu d'une fête par service | `UNION`, `BIND` |
| `q11-top-calories.rq` | Classement calorique | `IF` imbriqués, `ORDER BY DESC`, `LIMIT` |
| `q12-est-vegetarien.rq` | Ce plat est-il végétarien ? | **`ASK`** |
| `q13-graphe-plat.rq` | Sous-graphe RDF d'un plat | **`CONSTRUCT`** (export JSON-LD / Turtle) |

Les paramètres sont injectés par `ParameterizedSparqlString` (IRI et littéraux typés échappés) :
pas de concaténation de chaînes, donc pas d'injection SPARQL.

---

## 5. Web service REST

Base : `http://localhost:8088` — toutes les réponses sont en JSON
(`{requete, inference, nombre, parametres, resultats}`), les erreurs aussi
(`{horodatage, statut, erreur, message, chemin}` avec 400 / 404 / 405 / 500).

| # | Méthode et route | Exemple |
|---|---|---|
| 1 | `GET /api/plats?type=&region=&maxCalories=` | `/api/plats?type=Dessert&inference=false` |
| 2 | `GET /api/plats/{id}` | `/api/plats/BrikOeuf` |
| 3 | `GET /api/plats/{id}/graphe?format=jsonld\|turtle` | `/api/plats/Lablabi/graphe?format=turtle` |
| 4 | `GET /api/plats/vegetariens?vegan=` | `/api/plats/vegetariens?vegan=true` |
| 5 | `GET /api/plats/par-ingredient/{ingredient}` | `/api/plats/par-ingredient/Harissa` |
| 6 | `GET /api/plats/top-calories?limit=` | `/api/plats/top-calories?limit=5` |
| 7 | `GET /api/regions/statistiques?minPlats=` | `/api/regions/statistiques?minPlats=2` |
| 8 | `GET /api/restaurants?gouvernorat=&noteMin=&prixMax=` | `/api/restaurants?gouvernorat=Tunis&noteMin=4` |
| 9 | `GET /api/chefs?experienceMin=` | `/api/chefs?experienceMin=10` |
| 10 | `GET /api/allergenes/{allergene}/plats?mode=contient\|sans` | `/api/allergenes/Gluten/plats?mode=sans` |
| 11 | `GET /api/occasions/{occasion}/menu` | `/api/occasions/Ramadan/menu` |
| 12 | `GET /api/inference/statistiques` | |
| 13 | `GET /api/inference/triplets?predicat=&sujet=&limit=` | `/api/inference/triplets?sujet=NadiaJlassi` |
| 14 | `GET /api/inference/comparaison` | |
| 15 | `POST /api/sparql` (SELECT / ASK uniquement) | `{"requete": "SELECT …", "inference": true}` |
| — | `GET /api/referentiels`, `GET /api/sparql/requetes/{nom}`, `GET /api` | identifiants, texte des requêtes, index |

Exemples d'erreurs gérées : plat inconnu → 404 ; `type=Burger`, `maxCalories=abc`, `limit=0`,
`noteMin=9`, identifiant avec caractères interdits, requête SPARQL mal formée ou de mise à jour → 400.

### Architecture du code

```
tn.polytech.gastro
├── config/KnowledgeBase.java        chargement Turtle, raisonneur RDFS + règles, graphes base / enrichi / inférés
├── service/SparqlService.java       exécution des .rq (SELECT / ASK / CONSTRUCT), paramètres, conversion JSON
├── service/GastronomieService.java  logique métier, validation des paramètres, existence des ressources
├── service/InferenceService.java    statistiques, triplets inférés, comparaison avec / sans
├── controller/                      PlatController, ExplorationController, InferenceController, SparqlController, AccueilController
├── dto/                             ApiResponse, ErrorResponse, SparqlRequest
├── exception/                       GlobalExceptionHandler, ResourceNotFoundException, BadRequestException
└── vocabulary/GT.java               constantes du vocabulaire
```

---

## 6. Déclaration d'usage de l'IA générative

Conformément aux règles du projet, un assistant d'IA générative (Claude, Anthropic) a été utilisé comme aide
pour la rédaction du code Java, des requêtes et de la documentation. La modélisation, les choix de règles et
les résultats ont été vérifiés et sont expliqués en soutenance.
