package tn.polytech.gastro.service;

import org.apache.jena.datatypes.xsd.XSDDatatype;
import org.apache.jena.query.*;
import org.apache.jena.rdf.model.Literal;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.RDFNode;
import org.apache.jena.rdf.model.Resource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import tn.polytech.gastro.config.KnowledgeBase;
import tn.polytech.gastro.exception.BadRequestException;
import tn.polytech.gastro.vocabulary.GT;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Exécute les requêtes SPARQL stockées dans src/main/resources/sparql/*.rq.
 * <p>
 * Les paramètres sont injectés avec {@link ParameterizedSparqlString} (IRI et littéraux typés
 * correctement échappés) : aucune concaténation de chaînes, donc pas d'injection SPARQL.
 * Un paramètre non fourni reste une variable libre ; les requêtes sont écrites pour que
 * le filtre correspondant soit alors neutre (COALESCE / EXISTS).
 */
@Service
public class SparqlService {

    /** Variables issues de GROUP_CONCAT, renvoyées en tableaux JSON. */
    private static final Set<String> CHAMPS_LISTE = Set.of(
            "categories", "ingredients", "ingredientsPrincipaux", "epices", "allergenes",
            "occasions", "specialites", "ingredientsEnCause");

    private final KnowledgeBase kb;
    private final Map<String, String> cache = new ConcurrentHashMap<>();

    public SparqlService(KnowledgeBase kb) {
        this.kb = kb;
    }

    // ------------------------------------------------------------------ SELECT

    public List<Map<String, Object>> select(String fichier, Map<String, RDFNode> params, boolean inference, Integer limit) {
        Query query = preparer(fichier, params);
        if (limit != null) query.setLimit(limit);
        return executerSelect(query, kb.model(inference));
    }

    public List<Map<String, Object>> executerSelect(Query query, Model model) {
        try (QueryExecution qe = QueryExecutionFactory.create(query, model)) {
            ResultSet rs = qe.execSelect();
            List<String> vars = rs.getResultVars();
            List<Map<String, Object>> lignes = new ArrayList<>();
            while (rs.hasNext()) {
                QuerySolution sol = rs.next();
                Map<String, Object> ligne = new LinkedHashMap<>();
                for (String v : vars) {
                    RDFNode n = sol.get(v);
                    ligne.put(v, CHAMPS_LISTE.contains(v) ? enListe(n) : versJava(n));
                }
                lignes.add(ligne);
            }
            return lignes;
        }
    }

    // ------------------------------------------------------------------ ASK / CONSTRUCT

    public boolean ask(String fichier, Map<String, RDFNode> params, boolean inference) {
        try (QueryExecution qe = QueryExecutionFactory.create(preparer(fichier, params), kb.model(inference))) {
            return qe.execAsk();
        }
    }

    public boolean executerAsk(Query query, Model model) {
        try (QueryExecution qe = QueryExecutionFactory.create(query, model)) {
            return qe.execAsk();
        }
    }

    public Model construct(String fichier, Map<String, RDFNode> params, boolean inference) {
        try (QueryExecution qe = QueryExecutionFactory.create(preparer(fichier, params), kb.model(inference))) {
            Model m = qe.execConstruct();
            m.setNsPrefixes(kb.base().getNsPrefixMap());
            return m;
        }
    }

    // ------------------------------------------------------------------ outils

    /** Charge le texte de la requête, retire les commentaires et injecte les paramètres. */
    public Query preparer(String fichier, Map<String, RDFNode> params) {
        ParameterizedSparqlString pss = new ParameterizedSparqlString(texte(fichier));
        if (params != null) params.forEach(pss::setParam);
        return pss.asQuery();
    }

    /** Texte brut (sans commentaires) d'une requête, mis en cache. */
    public String texte(String fichier) {
        return cache.computeIfAbsent(fichier, f -> {
            try (InputStream in = new ClassPathResource("sparql/" + f).getInputStream()) {
                String brut = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                return brut.lines().filter(l -> !l.trim().startsWith("#")).collect(Collectors.joining("\n"));
            } catch (IOException e) {
                throw new UncheckedIOException("Requête introuvable : " + f, e);
            }
        });
    }

    /** Texte complet (avec commentaires), pour l'affichage pédagogique. */
    public String texteCommente(String fichier) {
        try (InputStream in = new ClassPathResource("sparql/" + fichier).getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Requête introuvable : " + fichier, e);
        }
    }

    /** Valide un identifiant de ressource fourni par l'utilisateur (ex. "BrikOeuf"). */
    public static Resource ressource(String id, String nomParametre) {
        if (id == null || !id.matches("[A-Za-z0-9_-]{1,64}")) {
            throw new BadRequestException("Identifiant invalide pour '" + nomParametre + "' : " + id
                    + " (lettres, chiffres, '_' ou '-' uniquement)");
        }
        return GT.res(id);
    }

    public static RDFNode entier(long v)        { return org.apache.jena.rdf.model.ResourceFactory.createTypedLiteral(String.valueOf(v), XSDDatatype.XSDinteger); }
    public static RDFNode decimal(BigDecimal v) { return org.apache.jena.rdf.model.ResourceFactory.createTypedLiteral(v.toPlainString(), XSDDatatype.XSDdecimal); }

    /** Conversion d'un nœud RDF en valeur JSON lisible. */
    public static Object versJava(RDFNode n) {
        if (n == null) return null;
        if (n.isLiteral()) {
            Literal l = n.asLiteral();
            Object v;
            try { v = l.getValue(); } catch (Exception e) { v = l.getLexicalForm(); }
            if (v instanceof Number || v instanceof Boolean) return v;
            return l.getLexicalForm();
        }
        if (n.isURIResource()) return identifiant(n.asResource().getURI());
        return n.toString();
    }

    /** res:BrikOeuf -> "BrikOeuf" ; gt:Plat -> "gt:Plat" ; autre IRI -> IRI complète. */
    public static String identifiant(String uri) {
        if (uri.startsWith(GT.RES)) return uri.substring(GT.RES.length());
        if (uri.startsWith(GT.NS)) return "gt:" + uri.substring(GT.NS.length());
        return uri;
    }

    private static List<String> enListe(RDFNode n) {
        if (n == null || !n.isLiteral() || n.asLiteral().getLexicalForm().isBlank()) return List.of();
        return Arrays.stream(n.asLiteral().getLexicalForm().split(", ")).sorted().toList();
    }
}
