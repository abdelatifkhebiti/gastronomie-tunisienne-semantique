package tn.polytech.gastro.controller;

import org.springframework.web.bind.annotation.*;
import tn.polytech.gastro.dto.ApiResponse;
import tn.polytech.gastro.service.GastronomieService;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Régions, restaurants, chefs, allergènes, occasions et référentiels. */
@RestController
@RequestMapping("/api")
public class ExplorationController {

    private final GastronomieService service;

    public ExplorationController(GastronomieService service) {
        this.service = service;
    }

    /** API 7 — Statistiques par gouvernorat (agrégats, sous-requêtes, HAVING). */
    @GetMapping("/regions/statistiques")
    public ApiResponse<List<Map<String, Object>>> statistiques(
            @RequestParam(name = "minPlats", defaultValue = "1") int minPlats,
            @RequestParam(name = "inference", defaultValue = "true") boolean inference) {
        return ApiResponse.of("q05-statistiques-regions", inference, Map.of("minPlats", minPlats),
                service.statistiquesRegions(minPlats, inference));
    }

    /** API 8 — Restaurants. Ex. /api/restaurants?gouvernorat=Tunis&noteMin=4 */
    @GetMapping("/restaurants")
    public ApiResponse<List<Map<String, Object>>> restaurants(
            @RequestParam(name = "gouvernorat", required = false) String gouvernorat,
            @RequestParam(name = "noteMin", defaultValue = "0") BigDecimal noteMin,
            @RequestParam(name = "prixMax", defaultValue = "1000") BigDecimal prixMax,
            @RequestParam(name = "inference", defaultValue = "true") boolean inference) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("gouvernorat", gouvernorat); p.put("noteMin", noteMin); p.put("prixMax", prixMax);
        return ApiResponse.of("q06-restaurants", inference, p, service.restaurants(gouvernorat, noteMin, prixMax, inference));
    }

    /** API 9 — Chefs (foaf:Person). Ex. /api/chefs?experienceMin=10 */
    @GetMapping("/chefs")
    public ApiResponse<List<Map<String, Object>>> chefs(
            @RequestParam(name = "experienceMin", defaultValue = "0") int experienceMin,
            @RequestParam(name = "inference", defaultValue = "true") boolean inference) {
        return ApiResponse.of("q07-chefs", inference, Map.of("experienceMin", experienceMin),
                service.chefs(experienceMin, inference));
    }

    /** API 10 — Plats contenant / sans un allergène. Ex. /api/allergenes/Gluten/plats?mode=sans */
    @GetMapping("/allergenes/{allergene}/plats")
    public ApiResponse<List<Map<String, Object>>> allergene(
            @PathVariable("allergene") String allergene,
            @RequestParam(name = "mode", defaultValue = "contient") String mode,
            @RequestParam(name = "inference", defaultValue = "true") boolean inference) {
        String q = "sans".equals(mode) ? "q09-plats-sans-allergene" : "q08-plats-allergene";
        return ApiResponse.of(q, inference, Map.of("allergene", allergene, "mode", mode),
                service.platsAllergene(allergene, mode, inference));
    }

    /** API 11 — Menu complet d'une occasion, regroupé par service. Ex. /api/occasions/Ramadan/menu */
    @GetMapping("/occasions/{occasion}/menu")
    public ApiResponse<Map<String, List<Map<String, Object>>>> menu(
            @PathVariable("occasion") String occasion,
            @RequestParam(name = "inference", defaultValue = "true") boolean inference) {
        return ApiResponse.of("q10-menu-occasion", inference, Map.of("occasion", occasion),
                service.menuOccasion(occasion, inference));
    }

    /** Référentiels (identifiants utilisables comme paramètres). */
    @GetMapping("/referentiels")
    public Map<String, Object> referentiels() {
        return service.referentiels();
    }
}
