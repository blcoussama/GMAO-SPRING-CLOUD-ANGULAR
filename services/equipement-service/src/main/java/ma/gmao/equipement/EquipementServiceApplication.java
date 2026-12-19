package ma.gmao.equipement;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Service des équipements : équipements de production, criticité et nomenclature des pièces.
 */
@SpringBootApplication
public class EquipementServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(EquipementServiceApplication.class, args);
    }
}
