package tn.polytech.gastro.controller;

import org.apache.jena.query.Query;
import org.apache.jena.query.QueryFactory;
import org.springframework.web.bind.annotation.*;
import tn.polytech.gastro.config.KnowledgeBase;
import tn.polytech.gastro.dto.ApiResponse;
import tn.polytech.gastro.dto.SparqlRequest;
import tn.polytech.gastro.exception.BadRequestException;
import tn.polytech.gastro.exception.ResourceNotFoundException;
import tn.polytech.gastro.service.SparqlService;

import java.util.List;
import java.util.Map;

/** Point d'accès SPARQL en lecture seule + consultation du texte des requêtes. */
@RestController
@RequestMapping("/api/sparql")
public class SparqlController {

    public static final List<String> REQUETES = List.of(
            "q01-plats.rq", "q02-plat-detail.rq", "q03-plats-vegetariens.rq", "q04-plats-par-ingredient.rq",
            "q05-statistiques-regions.rq", "q06-restaurants.rq", "q07-chefs.rq", "q08-plats-allergene.rq",
            "q09-plats-sans-allergene.rq", "q10-menu-occasion.rq", "q11-top-calories.rq",
            "q12-est-vegetarien.rq", "q13-graphe-plat.rq");

    private static final int LIMITE_MAX = 500;

    private final SparqlService sparql;
    private final KnowledgeBase kb;

    public SparqlController(SparqlService sparql, KnowledgeBase kb) {
        this.sparql = sparql;
        this.kb = kb;
    }

    /** API 15 — Exécute une requête SELECT ou ASK libre (lecture seule, 500 lignes max). */
    @PostMapping
    public ApiResponse<Object> executer(@RequestBody SparqlRequest body) {
        if (body == null || body.requete() == null || body.requete().isBlank()) {
            throw new BadRequestException("Le champ 'requete' est obligatoire");
        }
        boolean inference = body.inference() == null || body.inference();
        Query q = QueryFactory.create(body.requete());   // QueryParseException -> 400
        if (q.isSelectType()) {
            if (!q.hasLimit() || q.getLimit() > LIMITE_MAX) q.setLimit(LIMITE_MAX);
            return ApiResponse.of("requête libre (SELECT)", inference, Map.of(), sparql.executerSelect(q, kb.model(inference)));
        }
        if (q.isAskType()) {
            return ApiResponse.of("requête libre (ASK)", inference, Map.of(), sparql.executerAsk(q, kb.model(inference)));
        }
        throw new BadRequestException("Seules les requêtes SELECT et ASK sont autorisées sur ce point d'accès");
    }

    /** Liste des requêtes du projet. */
    @GetMapping("/requetes")
    public List<String> requetes() {
        return REQUETES;
    }

    /** Texte d'une requête du projet. Ex. /api/sparql/requetes/q03-plats-vegetariens.rq */
    @GetMapping(value = "/requetes/{nom:.+}", produces = "text/plain;charset=UTF-8")
    public String requete(@PathVariable("nom") String nom) {
        if (!REQUETES.contains(nom)) throw new ResourceNotFoundException("Requête inconnue : " + nom);
        return sparql.texteCommente(nom);
    }
}
