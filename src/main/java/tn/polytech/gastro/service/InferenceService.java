package tn.polytech.gastro.service;

import org.apache.jena.rdf.model.*;
import org.apache.jena.reasoner.rulesys.Rule;
import org.apache.jena.vocabulary.RDF;
import org.springframework.stereotype.Service;
import tn.polytech.gastro.config.KnowledgeBase;
import tn.polytech.gastro.exception.BadRequestException;

import java.util.*;

/** Présentation des données inférées et comparaison des résultats avec / sans inférence. */
@Service
public class InferenceService {

    private final KnowledgeBase kb;
    private final GastronomieService gastro;

    public InferenceService(KnowledgeBase kb, GastronomieService gastro) {
        this.kb = kb;
        this.gastro = gastro;
    }

    /** Taille des graphes et répartition des triplets inférés par prédicat (et par classe pour rdf:type). */
    public Map<String, Object> statistiques() {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("tripletsBase", kb.base().size());
        s.put("tripletsApresRDFS", kb.rdfsOnly().size());
        s.put("tripletsEnrichis", kb.enrichi().size());
        s.put("tripletsInferes", kb.inferes().size());
        s.put("tripletsInferesParRDFS", kb.rdfsOnly().size() - kb.base().size());
        s.put("tripletsInferesParReglesMetier", kb.enrichi().size() - kb.rdfsOnly().size());

        Map<String, Integer> parPredicat = new TreeMap<>();
        kb.inferes().listStatements().forEachRemaining(st -> {
            String cle = st.getPredicate().equals(RDF.type)
                    ? "rdf:type " + court(st.getObject())
                    : court(st.getPredicate());
            parPredicat.merge(cle, 1, Integer::sum);
        });
        s.put("inferesParPredicat", parPredicat);

        List<String> regles = new ArrayList<>();
        regles.add("R1 (rdfs9)  subClassOf : (?x a A), (A subClassOf B) => (?x a B)");
        regles.add("R2 (rdfs7)  subPropertyOf : (?s p ?o), (p subPropertyOf q) => (?s q ?o)");
        regles.add("R3 (rdfs2)  domain : (?s p ?o), (p domain C) => (?s a C)");
        regles.add("R4 (rdfs3)  range : (?s p ?o), (p range C) => (?o a C)");
        for (Rule r : kb.regles()) regles.add(r.getName());
        s.put("regles", regles);
        return s;
    }

    /** Liste des triplets inférés, filtrable par prédicat (ex. "presenteAllergene", "type"). */
    public List<Map<String, String>> triplets(String predicat, String sujet, int limit) {
        if (limit < 1 || limit > 1000) throw new BadRequestException("limit doit être compris entre 1 et 1000");
        List<Map<String, String>> l = new ArrayList<>();
        StmtIterator it = kb.inferes().listStatements();
        while (it.hasNext()) {
            Statement st = it.next();
            if (predicat != null && !st.getPredicate().getLocalName().equalsIgnoreCase(predicat)) continue;
            if (sujet != null && !(st.getSubject().isURIResource() && st.getSubject().getLocalName().equals(sujet))) continue;
            Map<String, String> t = new LinkedHashMap<>();
            t.put("sujet", court(st.getSubject()));
            t.put("predicat", court(st.getPredicate()));
            t.put("objet", court(st.getObject()));
            l.add(t);
        }
        l.sort(Comparator.comparing((Map<String, String> m) -> m.get("predicat"))
                .thenComparing(m -> m.get("sujet")).thenComparing(m -> m.get("objet")));
        return l.size() > limit ? l.subList(0, limit) : l;
    }

    /** Exécute chaque requête métier sur les deux graphes et explique l'écart. */
    public List<Map<String, Object>> comparaison() {
        List<Map<String, Object>> c = new ArrayList<>();
        c.add(ligne("Q1 Desserts (type=Dessert)", "R1 subClassOf",
                "Sans inférence, les pâtisseries (Makroudh, Baklawa...) ne sont pas vues comme des desserts.",
                inf -> gastro.plats("Dessert", null, null, inf).size()));
        c.add(ligne("Q3 Plats végétariens", "R1 + R2 + R5",
                "Sans inférence, gt:aIngredientPrincipal n'est pas un gt:aIngredient et gt:Viande n'est pas une gt:ChairAnimale : "
                        + "la négation ne trouve rien à exclure et TOUS les plats paraissent végétariens (résultat faux).",
                inf -> gastro.vegetariens(false, inf).size()));
        c.add(ligne("Q4 Plats à la harissa", "R2 subPropertyOf",
                "La harissa est déclarée via gt:aEpice, sous-propriété de gt:aIngredient : invisible sans inférence.",
                inf -> gastro.parIngredient("Harissa", inf).size()));
        c.add(ligne("Q5 Plats épicés (somme sur les régions)", "R7 plat épicé",
                "La classe gt:PlatEpice n'existe que par la règle niveauEpice >= 3.",
                inf -> gastro.statistiquesRegions(1, inf).stream()
                        .mapToInt(r -> ((Number) r.get("nbPlatsEpices")).intValue()).sum()));
        c.add(ligne("Q6 Restaurants (avec gouvernorat)", "R8 chaîne de propriétés + R3 domain",
                "gt:dansGouvernorat est déduit de situeDans + villeDe ; « La Corniche de Bizerte » n'est typé Restaurant que par rdfs:domain.",
                inf -> gastro.restaurants(null, java.math.BigDecimal.ZERO, java.math.BigDecimal.valueOf(1000), inf).size()));
        c.add(ligne("Q7 Chefs (foaf:Person)", "R1 subClassOf + R2 + R3 domain",
                "gt:Chef ⊑ foaf:Person ; Nadia Jlassi n'a aucun rdf:type, elle est déduite Chef par le domain de gt:estChefExecutifDe.",
                inf -> gastro.chefs(0, inf).size()));
        c.add(ligne("Q8 Plats contenant du gluten", "R2 + R6 propagation des allergènes",
                "gt:presenteAllergene n'existe qu'après inférence.",
                inf -> gastro.platsAllergene("Gluten", "contient", inf).size()));
        c.add(ligne("Q9 Plats SANS gluten", "R2 + R6",
                "Sans inférence, les 27 plats seraient proposés à un cœliaque : l'inférence évite une erreur dangereuse.",
                inf -> gastro.platsAllergene("Gluten", "sans", inf).size()));
        c.add(ligne("Q10 Menu du Ramadan", "R1 subClassOf (Soupe ⊑ Entrée, Pâtisserie ⊑ Dessert)",
                "Les soupes (chorba) et le masfouf n'apparaissent dans les services qu'avec l'inférence.",
                inf -> gastro.menuOccasion("Ramadan", inf).values().stream().mapToInt(List::size).sum()));
        return c;
    }

    private interface Compteur { int compter(boolean inference); }

    private static Map<String, Object> ligne(String requete, String regles, String commentaire, Compteur f) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("requete", requete);
        m.put("sansInference", f.compter(false));
        m.put("avecInference", f.compter(true));
        m.put("reglesMobilisees", regles);
        m.put("commentaire", commentaire);
        return m;
    }

    private String court(RDFNode n) {
        if (n.isLiteral()) return n.asLiteral().getLexicalForm();
        if (n.isAnon()) return "_:b";
        String uri = n.asResource().getURI();
        String qn = kb.base().qnameFor(uri);
        return qn != null ? qn : uri;
    }
}
