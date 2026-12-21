package tn.polytech.gastro.controller;

import org.springframework.web.bind.annotation.*;
import tn.polytech.gastro.dto.ApiResponse;
import tn.polytech.gastro.service.InferenceService;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Présentation de l'inférence : statistiques, triplets inférés, comparaison avec / sans. */
@RestController
@RequestMapping("/api/inference")
public class InferenceController {

    private final InferenceService service;

    public InferenceController(InferenceService service) {
        this.service = service;
    }

    /** API 12 — Taille des graphes et répartition des déductions. */
    @GetMapping("/statistiques")
    public Map<String, Object> statistiques() {
        return service.statistiques();
    }

    /** API 13 — Triplets inférés. Ex. /api/inference/triplets?predicat=presenteAllergene ou ?sujet=NadiaJlassi */
    @GetMapping("/triplets")
    public ApiResponse<List<Map<String, String>>> triplets(
            @RequestParam(name = "predicat", required = false) String predicat,
            @RequestParam(name = "sujet", required = false) String sujet,
            @RequestParam(name = "limit", defaultValue = "200") int limit) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("predicat", predicat); p.put("sujet", sujet); p.put("limit", limit);
        return ApiResponse.of("graphe enrichi \\ graphe de base", true, p, service.triplets(predicat, sujet, limit));
    }

    /** API 14 — Comparaison des résultats des requêtes métier avec et sans inférence. */
    @GetMapping("/comparaison")
    public ApiResponse<List<Map<String, Object>>> comparaison() {
        return ApiResponse.of("comparaison", true, Map.of(), service.comparaison());
    }
}
