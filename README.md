# Gastronomie tunisienne : base de connaissances sémantique

Mini-projet Web sémantique · BDIA3-TA · Enseignante : Mme Ahlem TAYACHI
Réalisé par **KHEBITI Abdelatif** (monôme)

Une base RDF (Turtle) sur la cuisine tunisienne, enrichie par **inférence**, interrogée en **SPARQL**
et exposée par un **web service REST** (Spring Boot + Apache Jena) qui renvoie du JSON.

## Lancer le projet

1. Ouvrir le dossier dans **IntelliJ IDEA** (le fichier `pom.xml` est détecté automatiquement).
2. Ouvrir `src/main/java/tn/polytech/gastro/GastronomieApplication.java` et cliquer sur **Run** (▶).
3. Aller sur **http://localhost:8088** : une page de démo appelle toutes les API.

Au démarrage, la console affiche : `Base : 258 triplets | apres inference : 531 triplets | triplets deduits sur les donnees : 70`.

En ligne de commande : `mvn spring-boot:run`. Java 17 ou plus.

## Contenu du projet

```
src/main/resources/
  gastronomie.ttl      la base : vocabulaire RDFS + données (13 plats, 20 ingrédients, 6 régions, 3 chefs)
  regles.rules         les 3 règles d'inférence métier (R4, R5, R6)
  sparql/q1 … q6.rq    les 6 requêtes SPARQL
  static/index.html    la page de démonstration
src/main/java/tn/polytech/gastro/
  GastronomieApplication.java   démarrage
  RdfService.java               charge le Turtle, applique l'inférence, exécute le SPARQL
  GastroController.java         les 8 API REST
  GestionErreurs.java, NotFoundException.java   erreurs en JSON (400 / 404)
docs/schema.png        schéma graphique du vocabulaire
```

## 1. Vocabulaire RDFS

![schéma](docs/schema.png)

- **11 classes** : `Plat` (sous-classes `PlatPrincipal`, `Entree`, `Dessert`, `PlatNonVegetarien`),
  `Ingredient` (sous-classes `Viande`, `Poisson`), `Allergene`, `Region`, `Chef` (sous-classe de `foaf:Person`).
- **8 propriétés**, toutes avec `rdfs:domain` et `rdfs:range` : `aIngredient`, `aIngredientPrincipal`
  (**sous-propriété** de `aIngredient`), `origineRegion`, `contientAllergene`, `presenteAllergene`,
  `specialite`, `calories`, `tempsPreparation`.
- **Vocabulaire réutilisé** : FOAF (`foaf:Person`, `foaf:name`).

## 2. Requêtes SPARQL

| Requête | Question | Notion SPARQL |
|---|---|---|
| Q1 | Plats d'un type (Plat, Dessert…) | sélection simple, ORDER BY |
| Q2 | Fiche d'un plat : ingrédients et allergènes | OPTIONAL, GROUP_CONCAT |
| Q3 | Plats végétariens | FILTER NOT EXISTS |
| Q4 | Plats contenant un allergène | propriété déduite |
| Q5 | Nombre de plats et calories moyennes par région | COUNT, AVG, GROUP BY |
| Q6 | Chefs et leurs spécialités | FOAF, GROUP_CONCAT |

## 3. Inférence

| Règle | Exemple |
|---|---|
| R1 `rdfs:subClassOf` | `Makroudh a Dessert` ⇒ `Makroudh a Plat` ; `Chef` ⇒ `foaf:Person` |
| R2 `rdfs:subPropertyOf` | `aIngredientPrincipal Semoule` ⇒ `aIngredient Semoule` |
| R3 `rdfs:domain` / `rdfs:range` | Nadia Jlassi n'a pas de type ; `specialite` ⇒ elle est `Chef` |
| R4 règle métier | un plat avec de la **viande** ⇒ `PlatNonVegetarien` |
| R5 règle métier | un plat avec du **poisson** ⇒ `PlatNonVegetarien` |
| R6 règle métier | ingrédient avec un allergène ⇒ le plat `presenteAllergene` cet allergène |

Résultat : **70 triplets déduits** sur les données (liste complète : `/api/inference/triplets`).

**Comparaison sans / avec inférence** (`/api/inference/comparaison`) :

| Requête | Sans | Avec | Pourquoi |
|---|---:|---:|---|
| Q1 tous les plats (type Plat) | 0 | 13 | aucun plat n'est déclaré `Plat` directement (R1) |
| Q3 plats végétariens | 13 (faux) | 6 | sans R4/R5, aucun plat n'est marqué non végétarien |
| Q4 plats avec gluten | 0 | 7 | `presenteAllergene` n'existe que par R6 (et R2) |
| Q6 chefs (foaf:Person) | 0 | 3 | R1 (Chef ⊑ foaf:Person) et R3 pour Nadia |

## 4. Web service (port 8088)

| API | Exemple |
|---|---|
| 1 | `GET /api/plats?type=Dessert` |
| 2 | `GET /api/plats/BrikOeuf` |
| 3 | `GET /api/vegetariens` |
| 4 | `GET /api/allergenes/Gluten` |
| 5 | `GET /api/regions` |
| 6 | `GET /api/chefs` |
| 7 | `GET /api/inference/triplets` |
| 8 | `GET /api/inference/comparaison` |

Les API 1 à 6 acceptent `?inference=false` pour interroger la base **sans** inférence.
Erreurs en JSON : plat inconnu → 404, type invalide → 400.

## Usage de l'IA

Un assistant d'IA générative (Claude) a aidé à écrire le code et la documentation.
La modélisation, les règles et les résultats ont été vérifiés et sont expliqués en soutenance.
Les chefs sont des personnes fictives (données de démonstration).
