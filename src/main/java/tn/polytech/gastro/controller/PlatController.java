package tn.polytech.gastro.controller;

import org.apache.jena.rdf.model.Model;
import org.apache.jena.riot.RDFDataMgr;
import org.apache.jena.riot.RDFFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.polytech.gastro.dto.ApiResponse;
import tn.polytech.gastro.exception.BadRequestException;
import tn.polytech.gastro.service.GastronomieService;

import java.io.StringWriter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/plats")
public class PlatController {

    private final GastronomieService service;

    public PlatController(GastronomieService service) {
        this.service = service;
    }

    /** API 1 — Catalogue des plats, filtrable. Ex. /api/plats?type=Dessert&region=Kairouan&maxCalories=500 */
    @GetMapping
    public ApiResponse<List<Map<String, Object>>> lister(
            @RequestParam(name = "type", required = false) String type,
            @RequestParam(name = "region", required = false) String region,
            @RequestParam(name = "maxCalories", required = false) Integer maxCalories,
            @RequestParam(name = "inference", defaultValue = "true") boolean inference) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("type", type); p.put("region", region); p.put("maxCalories", maxCalories);
        return ApiResponse.of("q01-plats", inference, p, service.plats(type, region, maxCalories, inference));
    }

    /** API 2 — Fiche détaillée d'un plat (+ ASK végétarien). Ex. /api/plats/BrikOeuf */
    @GetMapping("/{id}")
    public ApiResponse<Map<String, Object>> detail(
            @PathVariable("id") String id,
            @RequestParam(name = "inference", defaultValue = "true") boolean inference) {
        return ApiResponse.of("q02-plat-detail + q12-est-vegetarien (ASK)", inference, Map.of("id", id),
                service.platDetail(id, inference));
    }

    /** API 3 — Sous-graphe RDF d'un plat (CONSTRUCT) en JSON-LD ou Turtle. Ex. /api/plats/Lablabi/graphe?format=turtle */
    @GetMapping("/{id}/graphe")
    public ResponseEntity<String> graphe(
            @PathVariable("id") String id,
            @RequestParam(name = "format", defaultValue = "jsonld") String format,
            @RequestParam(name = "inference", defaultValue = "true") boolean inference) {
        Model m = service.platGraphe(id, inference);
        StringWriter w = new StringWriter();
        switch (format.toLowerCase()) {
            case "jsonld" -> {
                RDFDataMgr.write(w, m, RDFFormat.JSONLD);
                return ResponseEntity.ok().contentType(MediaType.valueOf("application/ld+json")).body(w.toString());
            }
            case "turtle" -> {
                RDFDataMgr.write(w, m, RDFFormat.TURTLE_PRETTY);
                return ResponseEntity.ok().contentType(MediaType.valueOf("text/turtle;charset=UTF-8")).body(w.toString());
            }
            default -> throw new BadRequestException("format doit valoir 'jsonld' ou 'turtle'");
        }
    }

    /** API 4 — Plats végétariens (vegan=true : végétaliens). */
    @GetMapping("/vegetariens")
    public ApiResponse<List<Map<String, Object>>> vegetariens(
            @RequestParam(name = "vegan", defaultValue = "false") boolean vegan,
            @RequestParam(name = "inference", defaultValue = "true") boolean inference) {
        return ApiResponse.of("q03-plats-vegetariens", inference, Map.of("vegan", vegan),
                service.vegetariens(vegan, inference));
    }

    /** API 5 — Plats contenant un ingrédient. Ex. /api/plats/par-ingredient/Harissa */
    @GetMapping("/par-ingredient/{ingredient}")
    public ApiResponse<List<Map<String, Object>>> parIngredient(
            @PathVariable("ingredient") String ingredient,
            @RequestParam(name = "inference", defaultValue = "true") boolean inference) {
        return ApiResponse.of("q04-plats-par-ingredient", inference, Map.of("ingredient", ingredient),
                service.parIngredient(ingredient, inference));
    }

    /** API 6 — Classement calorique. Ex. /api/plats/top-calories?limit=5 */
    @GetMapping("/top-calories")
    public ApiResponse<List<Map<String, Object>>> topCalories(
            @RequestParam(name = "limit", defaultValue = "10") int limit,
            @RequestParam(name = "inference", defaultValue = "true") boolean inference) {
        return ApiResponse.of("q11-top-calories", inference, Map.of("limit", limit),
                service.topCalories(limit, inference));
    }
}
