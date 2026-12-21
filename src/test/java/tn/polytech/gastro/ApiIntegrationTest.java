package tn.polytech.gastro;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Tests d'intégration : chaque API répond en JSON, et l'inférence change bien les résultats.
 * Lancement : mvn test
 */
@SpringBootTest
@AutoConfigureMockMvc
class ApiIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Test
    void catalogueDesPlats() throws Exception {
        mvc.perform(get("/api/plats")).andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value(27))
                .andExpect(jsonPath("$.resultats[0].plat").value("AssidetZgougou"));
    }

    @Test
    void dessertsAvecEtSansInference() throws Exception {
        mvc.perform(get("/api/plats").param("type", "Dessert")).andExpect(jsonPath("$.nombre").value(7));
        mvc.perform(get("/api/plats").param("type", "Dessert").param("inference", "false")).andExpect(jsonPath("$.nombre").value(3));
    }

    @Test
    void vegetariens() throws Exception {
        mvc.perform(get("/api/plats/vegetariens")).andExpect(jsonPath("$.nombre").value(13));
        mvc.perform(get("/api/plats/vegetariens").param("inference", "false")).andExpect(jsonPath("$.nombre").value(27));
        mvc.perform(get("/api/plats/vegetariens").param("vegan", "true")).andExpect(jsonPath("$.nombre").value(5));
    }

    @Test
    void ficheDuPlat() throws Exception {
        mvc.perform(get("/api/plats/BrikOeuf")).andExpect(status().isOk())
                .andExpect(jsonPath("$.resultats.vegetarien").value(false))
                .andExpect(jsonPath("$.resultats.allergenes", hasItems("Gluten", "Poisson", "Œufs")));
        mvc.perform(get("/api/plats/Kafteji")).andExpect(jsonPath("$.resultats.vegetarien").value(true));
    }

    @Test
    void grapheJsonLd() throws Exception {
        mvc.perform(get("/api/plats/Lablabi/graphe")).andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/ld+json"));
    }

    @Test
    void ingredientHarissa() throws Exception {
        mvc.perform(get("/api/plats/par-ingredient/Harissa")).andExpect(jsonPath("$.nombre").value(12));
        mvc.perform(get("/api/plats/par-ingredient/Harissa").param("inference", "false")).andExpect(jsonPath("$.nombre").value(0));
    }

    @Test
    void restaurantsEtChefs() throws Exception {
        mvc.perform(get("/api/restaurants")).andExpect(jsonPath("$.nombre").value(9));
        mvc.perform(get("/api/restaurants").param("gouvernorat", "Tunis").param("noteMin", "4"))
                .andExpect(jsonPath("$.nombre").value(2));
        mvc.perform(get("/api/chefs")).andExpect(jsonPath("$.nombre").value(6));
        mvc.perform(get("/api/chefs").param("inference", "false")).andExpect(jsonPath("$.nombre").value(0));
    }

    @Test
    void allergenesEtMenu() throws Exception {
        mvc.perform(get("/api/allergenes/Gluten/plats")).andExpect(jsonPath("$.nombre").value(16));
        mvc.perform(get("/api/allergenes/Gluten/plats").param("mode", "sans")).andExpect(jsonPath("$.nombre").value(11));
        mvc.perform(get("/api/occasions/Ramadan/menu")).andExpect(status().isOk())
                .andExpect(jsonPath("$.resultats['1. Entrée']", hasSize(5)));
    }

    @Test
    void statistiquesEtInference() throws Exception {
        mvc.perform(get("/api/regions/statistiques").param("minPlats", "2")).andExpect(jsonPath("$.nombre").value(4));
        mvc.perform(get("/api/inference/statistiques")).andExpect(jsonPath("$.tripletsBase").value(924));
        mvc.perform(get("/api/inference/comparaison")).andExpect(jsonPath("$.nombre").value(9));
        mvc.perform(get("/api/inference/triplets").param("sujet", "NadiaJlassi"))
                .andExpect(jsonPath("$.resultats[*].objet", hasItem("foaf:Person")));
    }

    @Test
    void sparqlLibre() throws Exception {
        mvc.perform(post("/api/sparql").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requete\":\"PREFIX gt: <http://www.semanticweb.tn/gastronomie/ontologie#> SELECT ?p WHERE { ?p a gt:PlatEpice }\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value(10));
        mvc.perform(post("/api/sparql").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requete\":\"DELETE WHERE { ?s ?p ?o }\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void gestionDesErreurs() throws Exception {
        mvc.perform(get("/api/plats/Pizza")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.statut").value(404));
        mvc.perform(get("/api/plats").param("type", "Burger")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/plats").param("maxCalories", "abc")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/plats/top-calories").param("limit", "0")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/restaurants").param("noteMin", "9")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/allergenes/Gluten/plats").param("mode", "peutetre")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/plats/Brik$Oeuf")).andExpect(status().is4xxClientError());
    }
}
