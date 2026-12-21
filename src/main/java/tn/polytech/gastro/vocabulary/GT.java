package tn.polytech.gastro.vocabulary;

import org.apache.jena.rdf.model.Property;
import org.apache.jena.rdf.model.Resource;
import org.apache.jena.rdf.model.ResourceFactory;

/** Constantes du vocabulaire gt: (ontologie) et de l'espace de noms des ressources res:. */
public final class GT {
    public static final String NS  = "http://www.semanticweb.tn/gastronomie/ontologie#";
    public static final String RES = "http://www.semanticweb.tn/gastronomie/ressource/";

    public static final Resource Plat        = cls("Plat");
    public static final Resource Ingredient  = cls("Ingredient");
    public static final Resource ChairAnimale = cls("ChairAnimale");
    public static final Resource IngredientAnimal = cls("IngredientAnimal");
    public static final Resource Allergene   = cls("Allergene");
    public static final Resource Gouvernorat = cls("Gouvernorat");
    public static final Resource Occasion    = cls("Occasion");
    public static final Resource Restaurant  = cls("Restaurant");

    public static final Property aIngredient = prop("aIngredient");

    private GT() { }

    public static Resource cls(String local)  { return ResourceFactory.createResource(NS + local); }
    public static Property prop(String local) { return ResourceFactory.createProperty(NS + local); }
    public static Resource res(String id)     { return ResourceFactory.createResource(RES + id); }
}
