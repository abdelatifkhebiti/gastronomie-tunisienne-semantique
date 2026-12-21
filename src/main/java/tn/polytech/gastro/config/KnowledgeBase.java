package tn.polytech.gastro.config;

import org.apache.jena.rdf.model.*;
import org.apache.jena.reasoner.Reasoner;
import org.apache.jena.reasoner.rulesys.GenericRuleReasoner;
import org.apache.jena.reasoner.rulesys.RDFSRuleReasonerFactory;
import org.apache.jena.reasoner.rulesys.Rule;
import org.apache.jena.riot.Lang;
import org.apache.jena.riot.RDFDataMgr;
import org.apache.jena.vocabulary.ReasonerVocabulary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Charge la base de connaissances et construit les deux graphes exposés par l'API :
 * <ul>
 *   <li><b>base</b> : les triplets tels qu'écrits dans le fichier Turtle (SANS inférence) ;</li>
 *   <li><b>enrichi</b> : base + déductions du raisonneur RDFS (subClassOf, subPropertyOf,
 *       domain, range) + déductions des règles métier Jena (fichier .rules).</li>
 * </ul>
 * Les déductions sont matérialisées une seule fois au démarrage : les requêtes sont ensuite
 * rapides et le graphe des triplets inférés (enrichi \ base) peut être présenté.
 */
@Component
public class KnowledgeBase {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeBase.class);

    private final Model base;
    private final Model rdfsOnly;
    private final Model enrichi;
    private final Model inferes;
    private final List<Rule> regles;

    public KnowledgeBase(@Value("${kb.data:data/gastronomie-tn.ttl}") String dataPath,
                         @Value("${kb.rules:rules/regles-metier.rules}") String rulesPath) {
        long t0 = System.currentTimeMillis();

        // 1) Graphe de base (Turtle)
        this.base = ModelFactory.createDefaultModel();
        try (InputStream in = new ClassPathResource(dataPath).getInputStream()) {
            RDFDataMgr.read(base, in, Lang.TURTLE);
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de lire " + dataPath, e);
        }

        // 2) Raisonneur RDFS (niveau "simple" : règles rdfs2, rdfs3, rdfs5, rdfs7, rdfs9, rdfs11,
        //    sans les axiomes triviaux du type ?x rdf:type rdfs:Resource)
        Resource config = ModelFactory.createDefaultModel().createResource()
                .addProperty(ReasonerVocabulary.PROPsetRDFSLevel, ReasonerVocabulary.RDFS_SIMPLE);
        Reasoner rdfsReasoner = RDFSRuleReasonerFactory.theInstance().create(config);
        InfModel rdfsInf = ModelFactory.createInfModel(rdfsReasoner, base);

        // 3) Règles métier appliquées PAR-DESSUS le graphe RDFS (elles profitent de ses déductions)
        this.regles = chargerRegles(rulesPath);
        GenericRuleReasoner ruleReasoner = new GenericRuleReasoner(regles);
        ruleReasoner.setMode(GenericRuleReasoner.FORWARD_RETE);
        InfModel complet = ModelFactory.createInfModel(ruleReasoner, rdfsInf);

        // 4) Matérialisation
        this.rdfsOnly = ModelFactory.createDefaultModel().add(rdfsInf);
        this.enrichi = ModelFactory.createDefaultModel().add(complet);
        this.enrichi.setNsPrefixes(base.getNsPrefixMap());
        this.inferes = enrichi.difference(base);
        this.inferes.setNsPrefixes(base.getNsPrefixMap());

        log.info("Base de connaissances chargée en {} ms : {} triplets de base, {} après RDFS, {} au total ({} inférés, {} règles métier)",
                System.currentTimeMillis() - t0, base.size(), rdfsOnly.size(), enrichi.size(), inferes.size(), regles.size());
    }

    private static List<Rule> chargerRegles(String rulesPath) {
        try (InputStream in = new ClassPathResource(rulesPath).getInputStream();
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            return Rule.parseRules(Rule.rulesParserFromReader(reader));
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de lire " + rulesPath, e);
        }
    }

    /** Graphe à interroger selon le choix avec / sans inférence. */
    public Model model(boolean inference) { return inference ? enrichi : base; }

    public Model base()     { return base; }
    public Model rdfsOnly() { return rdfsOnly; }
    public Model enrichi()  { return enrichi; }
    public Model inferes()  { return inferes; }
    public List<Rule> regles() { return regles; }
}
