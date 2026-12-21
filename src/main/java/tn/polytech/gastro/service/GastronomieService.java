package tn.polytech.gastro.service;

import org.apache.jena.rdf.model.*;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.vocabulary.RDFS;
import org.springframework.stereotype.Service;
import tn.polytech.gastro.config.KnowledgeBase;
import tn.polytech.gastro.exception.BadRequestException;
import tn.polytech.gastro.exception.ResourceNotFoundException;
import tn.polytech.gastro.vocabulary.GT;

import java.math.BigDecimal;
import java.util.*;

/** Logique métier : vérifications d'existence, paramétrage et appel des requêtes SPARQL. */
@Service
public class GastronomieService {

    /** Types de plats acceptés par le filtre ?type= (classes du vocabulaire). */
    public static final List<String> TYPES_PLAT = List.of(
            "Plat", "PlatPrincipal", "Entree", "Soupe", "StreetFood", "Dessert", "Patisserie",
            "PlatEpice", "PlatNonVegetarien");

    private final KnowledgeBase kb;
    private final SparqlService sparql;

    public GastronomieService(KnowledgeBase kb, SparqlService sparql) {
        this.kb = kb;
        this.sparql = sparql;
    }

    // ------------------------------------------------------------------ plats

    public List<Map<String, Object>> plats(String type, String region, Integer maxCalories, boolean inference) {
        Map<String, RDFNode> p = new HashMap<>();
        if (type != null) {
            if (!TYPES_PLAT.contains(type)) {
                throw new BadRequestException("Type de plat inconnu : " + type + ". Valeurs possibles : " + TYPES_PLAT);
            }
            p.put("typeParam", GT.cls(type));
        }
        if (region != null) p.put("regionParam", existe(region, "region", GT.Gouvernorat));
        if (maxCalories != null) {
            if (maxCalories <= 0) throw new BadRequestException("maxCalories doit être strictement positif");
            p.put("maxCalories", SparqlService.entier(maxCalories));
        }
        return sparql.select("q01-plats.rq", p, inference, null);
    }

    public Map<String, Object> platDetail(String id, boolean inference) {
        Resource plat = existe(id, "id", GT.Plat);
        List<Map<String, Object>> rows = sparql.select("q02-plat-detail.rq", Map.of("plat", plat), inference, null);
        if (rows.isEmpty()) throw new ResourceNotFoundException("Plat introuvable : " + id);
        Map<String, Object> fiche = new LinkedHashMap<>();
        fiche.put("id", id);
        fiche.putAll(rows.get(0));
        fiche.put("vegetarien", sparql.ask("q12-est-vegetarien.rq", Map.of("plat", plat), inference));
        return fiche;
    }

    public Model platGraphe(String id, boolean inference) {
        return sparql.construct("q13-graphe-plat.rq", Map.of("plat", existe(id, "id", GT.Plat)), inference);
    }

    public List<Map<String, Object>> vegetariens(boolean vegan, boolean inference) {
        Resource exclue = vegan ? GT.IngredientAnimal : GT.ChairAnimale;
        return sparql.select("q03-plats-vegetariens.rq", Map.of("classeExclue", exclue), inference, null);
    }

    public List<Map<String, Object>> parIngredient(String ingredientId, boolean inference) {
        Resource ing = existe(ingredientId, "ingredient", GT.Ingredient);
        return sparql.select("q04-plats-par-ingredient.rq", Map.of("ingredient", ing), inference, null);
    }

    public List<Map<String, Object>> topCalories(int limit, boolean inference) {
        if (limit < 1 || limit > 50) throw new BadRequestException("limit doit être compris entre 1 et 50");
        return sparql.select("q11-top-calories.rq", Map.of(), inference, limit);
    }

    // ------------------------------------------------------------------ régions / restaurants / chefs

    public List<Map<String, Object>> statistiquesRegions(int minPlats, boolean inference) {
        if (minPlats < 1) throw new BadRequestException("minPlats doit être >= 1");
        return sparql.select("q05-statistiques-regions.rq", Map.of("minPlats", SparqlService.entier(minPlats)), inference, null);
    }

    public List<Map<String, Object>> restaurants(String gouvernorat, BigDecimal noteMin, BigDecimal prixMax, boolean inference) {
        if (noteMin.compareTo(BigDecimal.ZERO) < 0 || noteMin.compareTo(BigDecimal.valueOf(5)) > 0) {
            throw new BadRequestException("noteMin doit être comprise entre 0 et 5");
        }
        if (prixMax.compareTo(BigDecimal.ZERO) <= 0) throw new BadRequestException("prixMax doit être strictement positif");
        Map<String, RDFNode> p = new HashMap<>();
        p.put("noteMin", SparqlService.decimal(noteMin));
        p.put("prixMax", SparqlService.decimal(prixMax));
        if (gouvernorat != null) p.put("gouvParam", existe(gouvernorat, "gouvernorat", GT.Gouvernorat));
        return sparql.select("q06-restaurants.rq", p, inference, null);
    }

    public List<Map<String, Object>> chefs(int experienceMin, boolean inference) {
        if (experienceMin < 0) throw new BadRequestException("experienceMin doit être >= 0");
        return sparql.select("q07-chefs.rq", Map.of("experienceMin", SparqlService.entier(experienceMin)), inference, null);
    }

    // ------------------------------------------------------------------ allergènes / occasions

    public List<Map<String, Object>> platsAllergene(String allergeneId, String mode, boolean inference) {
        Resource a = existe(allergeneId, "allergene", GT.Allergene);
        return switch (mode) {
            case "contient" -> sparql.select("q08-plats-allergene.rq", Map.of("allergene", a), inference, null);
            case "sans"     -> sparql.select("q09-plats-sans-allergene.rq", Map.of("allergene", a), inference, null);
            default -> throw new BadRequestException("mode doit valoir 'contient' ou 'sans'");
        };
    }

    public Map<String, List<Map<String, Object>>> menuOccasion(String occasionId, boolean inference) {
        Resource occ = existe(occasionId, "occasion", GT.Occasion);
        Map<String, List<Map<String, Object>>> menu = new LinkedHashMap<>();
        for (Map<String, Object> row : sparql.select("q10-menu-occasion.rq", Map.of("occasion", occ), inference, null)) {
            String service = (String) row.remove("service");
            menu.computeIfAbsent(service, k -> new ArrayList<>()).add(row);
        }
        return menu;
    }

    // ------------------------------------------------------------------ référentiels (pour l'interface)

    public Map<String, Object> referentiels() {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("typesPlat", TYPES_PLAT);
        r.put("gouvernorats", instances(GT.Gouvernorat));
        r.put("allergenes", instances(GT.Allergene));
        r.put("occasions", instances(GT.Occasion));
        r.put("ingredients", instances(GT.Ingredient));
        r.put("plats", instances(GT.Plat));
        return r;
    }

    private List<Map<String, String>> instances(Resource classe) {
        Model m = kb.enrichi();
        List<Map<String, String>> l = new ArrayList<>();
        m.listSubjectsWithProperty(RDF.type, classe).forEachRemaining(s -> {
            Statement lab = s.getProperty(RDFS.label);
            l.add(Map.of("id", SparqlService.identifiant(s.getURI()),
                    "label", lab != null ? lab.getString() : s.getLocalName()));
        });
        l.sort(Comparator.comparing(x -> x.get("label")));
        return l;
    }

    // ------------------------------------------------------------------ outils

    /** Vérifie que la ressource existe et est du type attendu (dans le graphe enrichi), sinon 404. */
    private Resource existe(String id, String nomParametre, Resource type) {
        Resource r = SparqlService.ressource(id, nomParametre);
        if (!kb.enrichi().contains(r, RDF.type, type)) {
            throw new ResourceNotFoundException("Aucun(e) " + type.getLocalName() + " avec l'identifiant '" + id + "'");
        }
        return r;
    }
}
