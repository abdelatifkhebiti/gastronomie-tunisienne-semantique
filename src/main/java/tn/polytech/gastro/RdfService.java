package tn.polytech.gastro;

import org.apache.jena.query.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.reasoner.rulesys.GenericRuleReasoner;
import org.apache.jena.reasoner.rulesys.Rule;
import org.apache.jena.riot.Lang;
import org.apache.jena.riot.RDFDataMgr;
import org.apache.jena.vocabulary.RDF;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Cœur du projet :
 *  1. charge le fichier Turtle (graphe de BASE) ;
 *  2. construit le graphe ENRICHI = raisonneur RDFS + règles métier (regles.rules) ;
 *  3. exécute les requêtes SPARQL (fichiers .rq) sur l'un ou l'autre graphe.
 */
@Service
public class RdfService {

    public static final String GT = "http://www.gastro.tn/ontologie#";
    public static final String EX = "http://www.gastro.tn/data/";

    private final Model base;      // sans inférence
    private final Model enrichi;   // avec inférence
    private final Model inferes;   // uniquement les triplets déduits

    public RdfService() throws IOException {
        // 1. Graphe de base
        base = ModelFactory.createDefaultModel();
        try (InputStream in = new ClassPathResource("gastronomie.ttl").getInputStream()) {
            RDFDataMgr.read(base, in, Lang.TURTLE);
        }

        // 2a. Raisonneur RDFS : R1 subClassOf, R2 subPropertyOf, R3 domain / range
        InfModel rdfs = ModelFactory.createRDFSModel(base);

        // 2b. Règles métier R4, R5, R6 appliquées par-dessus le graphe RDFS
        List<Rule> regles = Rule.parseRules(Rule.rulesParserFromReader(
                new BufferedReader(new StringReader(lireTexte("regles.rules")))));
        InfModel complet = ModelFactory.createInfModel(new GenericRuleReasoner(regles), rdfs);

        // On garde une copie "figée" du résultat (plus rapide à interroger)
        enrichi = ModelFactory.createDefaultModel().add(complet);
        inferes = enrichi.difference(base);
        System.out.println(">>> Base : " + base.size() + " triplets | apres inference : "
                + enrichi.size() + " triplets | triplets deduits sur les donnees : " + tripletsInferes().size());
        System.out.println(">>> Ouvrir http://localhost:8088");
    }

    /** Exécute une requête SELECT. params : nom de variable -> valeur (IRI ou littéral). */
    public List<Map<String, Object>> select(String fichier, Map<String, RDFNode> params, boolean inference) {
        ParameterizedSparqlString pss = new ParameterizedSparqlString(sansCommentaires(lireTexte("sparql/" + fichier)));
        params.forEach(pss::setParam);

        List<Map<String, Object>> lignes = new ArrayList<>();
        try (QueryExecution qe = QueryExecutionFactory.create(pss.asQuery(), inference ? enrichi : base)) {
            ResultSet rs = qe.execSelect();
            while (rs.hasNext()) {
                QuerySolution sol = rs.next();
                Map<String, Object> ligne = new LinkedHashMap<>();
                for (String var : rs.getResultVars()) {
                    ligne.put(var, versJson(sol.get(var)));
                }
                lignes.add(ligne);
            }
        }
        return lignes;
    }

    /** Vrai si la ressource ex:id existe avec le type demandé (dans le graphe enrichi). */
    public boolean existe(String id, String classe) {
        return enrichi.contains(ressource(id), RDF.type, enrichi.createResource(GT + classe));
    }

    public Resource ressource(String id) {
        return ResourceFactory.createResource(EX + id);
    }

    public Resource classe(String nom) {
        return ResourceFactory.createResource(GT + nom);
    }

    /** Triplets déduits par l'inférence, sous forme lisible (ex:Lablabi  rdf:type  gt:Plat). */
    public List<String> tripletsInferes() {
        return inferes.listStatements().toList().stream()
                .filter(s -> !s.getPredicate().equals(org.apache.jena.vocabulary.RDFS.subClassOf)
                          && !s.getPredicate().equals(org.apache.jena.vocabulary.RDFS.subPropertyOf))
                .filter(s -> s.getSubject().isURIResource() && s.getSubject().getURI().startsWith(EX))
                .filter(s -> !s.getObject().isURIResource() || !s.getObject().asResource().getURI().contains("rdf-schema#Resource"))
                .map(s -> court(s.getSubject()) + "  " + court(s.getPredicate()) + "  " + court(s.getObject()))
                .sorted()
                .collect(Collectors.toList());
    }

    public Map<String, Long> tailles() {
        Map<String, Long> t = new LinkedHashMap<>();
        t.put("tripletsBase", base.size());
        t.put("tripletsApresInference", enrichi.size());
        t.put("tripletsDeduitsTotal", inferes.size());          // y compris les triplets techniques RDFS
        t.put("tripletsDeduitsSurLesDonnees", (long) tripletsInferes().size());
        return t;
    }

    // ------------------------------------------------------------ outils

    private static Object versJson(RDFNode n) {
        if (n == null) return null;
        if (n.isLiteral()) {
            Object v = n.asLiteral().getValue();
            return (v instanceof Number || v instanceof Boolean) ? v : n.asLiteral().getLexicalForm();
        }
        return court(n);
    }

    private static String court(RDFNode n) {
        if (n.isLiteral()) return n.asLiteral().getLexicalForm();
        if (n.isAnon()) return "_:b";
        String uri = n.asResource().getURI();
        if (uri.startsWith(EX)) return uri.substring(EX.length());
        if (uri.startsWith(GT)) return "gt:" + uri.substring(GT.length());
        if (uri.startsWith("http://xmlns.com/foaf/0.1/")) return "foaf:" + uri.substring(26);
        if (uri.equals(RDF.type.getURI())) return "rdf:type";
        return uri;
    }

    private static String sansCommentaires(String texte) {
        return texte.lines().filter(l -> !l.trim().startsWith("#")).collect(Collectors.joining("\n"));
    }

    private static String lireTexte(String chemin) {
        try (InputStream in = new ClassPathResource(chemin).getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Fichier introuvable : " + chemin, e);
        }
    }
}
