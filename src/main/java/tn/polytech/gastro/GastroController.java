package tn.polytech.gastro;

import org.apache.jena.rdf.model.RDFNode;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * Les 8 API REST. Toutes renvoient du JSON et acceptent ?inference=true|false
 * pour interroger le graphe enrichi (par défaut) ou le graphe de base.
 */
@RestController
@RequestMapping("/api")
public class GastroController {

    private static final List<String> TYPES = List.of("Plat", "PlatPrincipal", "Entree", "Dessert", "PlatNonVegetarien");

    private final RdfService rdf;

    public GastroController(RdfService rdf) {
        this.rdf = rdf;
    }

    /** API 1 : plats d'un type. Ex. /api/plats?type=Dessert */
    @GetMapping("/plats")
    public Map<String, Object> plats(@RequestParam(name = "type", defaultValue = "Plat") String type,
                                     @RequestParam(name = "inference", defaultValue = "true") boolean inference) {
        if (!TYPES.contains(type)) {
            throw new IllegalArgumentException("Type inconnu : " + type + ". Valeurs possibles : " + TYPES);
        }
        return reponse("Q1", inference, rdf.select("q1-plats-par-type.rq", Map.of("type", rdf.classe(type)), inference));
    }

    /** API 2 : fiche d'un plat. Ex. /api/plats/BrikOeuf */
    @GetMapping("/plats/{id}")
    public Map<String, Object> plat(@PathVariable("id") String id,
                                    @RequestParam(name = "inference", defaultValue = "true") boolean inference) {
        verifier(id, "Plat");
        return reponse("Q2", inference, rdf.select("q2-detail-plat.rq", Map.of("plat", rdf.ressource(id)), inference));
    }

    /** API 3 : plats végétariens. */
    @GetMapping("/vegetariens")
    public Map<String, Object> vegetariens(@RequestParam(name = "inference", defaultValue = "true") boolean inference) {
        return reponse("Q3", inference, rdf.select("q3-plats-vegetariens.rq", Map.of(), inference));
    }

    /** API 4 : plats contenant un allergène. Ex. /api/allergenes/Gluten */
    @GetMapping("/allergenes/{id}")
    public Map<String, Object> allergene(@PathVariable("id") String id,
                                         @RequestParam(name = "inference", defaultValue = "true") boolean inference) {
        verifier(id, "Allergene");
        return reponse("Q4", inference, rdf.select("q4-plats-allergene.rq", Map.of("allergene", rdf.ressource(id)), inference));
    }

    /** API 5 : statistiques par région. */
    @GetMapping("/regions")
    public Map<String, Object> regions(@RequestParam(name = "inference", defaultValue = "true") boolean inference) {
        return reponse("Q5", inference, rdf.select("q5-statistiques-regions.rq", Map.of(), inference));
    }

    /** API 6 : chefs (foaf:Person). */
    @GetMapping("/chefs")
    public Map<String, Object> chefs(@RequestParam(name = "inference", defaultValue = "true") boolean inference) {
        return reponse("Q6", inference, rdf.select("q6-chefs.rq", Map.of(), inference));
    }

    /** API 7 : les triplets déduits par l'inférence. */
    @GetMapping("/inference/triplets")
    public Map<String, Object> triplets() {
        Map<String, Object> r = new LinkedHashMap<>(rdf.tailles());
        r.put("triplets", rdf.tripletsInferes());
        return r;
    }

    /** API 8 : comparaison du nombre de résultats sans / avec inférence. */
    @GetMapping("/inference/comparaison")
    public List<Map<String, Object>> comparaison() {
        List<Map<String, Object>> c = new ArrayList<>();
        c.add(ligne("Q1 Tous les plats (type Plat)", "R1 subClassOf", "q1-plats-par-type.rq", Map.of("type", rdf.classe("Plat"))));
        c.add(ligne("Q3 Plats végétariens", "R2 + R4 + R5", "q3-plats-vegetariens.rq", Map.of()));
        c.add(ligne("Q4 Plats avec gluten", "R2 + R6", "q4-plats-allergene.rq", Map.of("allergene", rdf.ressource("Gluten"))));
        c.add(ligne("Q6 Chefs (foaf:Person)", "R1 + R3 domain", "q6-chefs.rq", Map.of()));
        return c;
    }

    // ------------------------------------------------------------ outils

    private Map<String, Object> ligne(String requete, String regles, String fichier, Map<String, RDFNode> params) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("requete", requete);
        m.put("sansInference", rdf.select(fichier, params, false).size());
        m.put("avecInference", rdf.select(fichier, params, true).size());
        m.put("regles", regles);
        return m;
    }

    private void verifier(String id, String classe) {
        if (!id.matches("[A-Za-z0-9_]{1,50}") || !rdf.existe(id, classe)) {
            throw new NotFoundException(classe + " introuvable : " + id);
        }
    }

    private static Map<String, Object> reponse(String requete, boolean inference, List<Map<String, Object>> resultats) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("requete", requete);
        r.put("inference", inference);
        r.put("nombre", resultats.size());
        r.put("resultats", resultats);
        return r;
    }
}
