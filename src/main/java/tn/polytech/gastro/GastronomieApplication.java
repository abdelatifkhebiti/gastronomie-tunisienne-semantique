package tn.polytech.gastro;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Lancement : bouton Run d'IntelliJ (ou mvn spring-boot:run) puis http://localhost:8088 */
@SpringBootApplication
public class GastronomieApplication {
    public static void main(String[] args) {
        SpringApplication.run(GastronomieApplication.class, args);
    }
}
