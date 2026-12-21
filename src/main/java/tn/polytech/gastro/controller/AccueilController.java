package tn.polytech.gastro.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/** Index de l'API (documentation minimale). */
@RestController
public class AccueilController {

    @GetMapping("/api")
    public Map<String, Object> index() {
        Map<String, String> e = new LinkedHashMap<>();
        e.put("GET  /api/plats?type=&region=&maxCalories=", "Catalogue des plats (Q1)");
        e.put("GET  /api/plats/{id}", "Fiche d'un plat + ASK végétarien (Q2, Q12)");
        e.put("GET  /api/plats/{id}/graphe?format=jsonld|turtle", "Sous-graphe RDF (CONSTRUCT, Q13)");
        e.put("GET  /api/plats/vegetariens?vegan=", "Plats végétariens / végétaliens (Q3)");
        e.put("GET  /api/plats/par-ingredient/{ingredient}", "Plats contenant un ingrédient (Q4)");
        e.put("GET  /api/plats/top-calories?limit=", "Classement calorique (Q11)");
        e.put("GET  /api/regions/statistiques?minPlats=", "Statistiques par gouvernorat (Q5)");
        e.put("GET  /api/restaurants?gouvernorat=&noteMin=&prixMax=", "Restaurants (Q6)");
        e.put("GET  /api/chefs?experienceMin=", "Chefs (Q7)");
        e.put("GET  /api/allergenes/{allergene}/plats?mode=contient|sans", "Allergènes (Q8, Q9)");
        e.put("GET  /api/occasions/{occasion}/menu", "Menu d'une fête (Q10)");
        e.put("GET  /api/inference/statistiques", "Taille des graphes et déductions");
        e.put("GET  /api/inference/triplets?predicat=&sujet=", "Triplets inférés");
        e.put("GET  /api/inference/comparaison", "Résultats avec / sans inférence");
        e.put("POST /api/sparql", "Requête SELECT/ASK libre {\"requete\":..., \"inference\":true}");
        e.put("GET  /api/sparql/requetes/{nom}", "Texte des requêtes SPARQL du projet");
        e.put("GET  /api/referentiels", "Identifiants disponibles");
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("projet", "Gastronomie tunisienne — Web sémantique (RDF/RDFS, SPARQL, inférence)");
        r.put("parametreCommun", "inference=true|false (défaut true) sur toutes les requêtes métier");
        r.put("endpoints", e);
        return r;
    }
}
