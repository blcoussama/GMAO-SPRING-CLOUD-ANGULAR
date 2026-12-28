package ma.gmao.maintenance.client;

import java.util.List;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient("batch-service")
public interface BatchClient {

    @GetMapping("/internal/parametres")
    List<Parametre> parametres(@RequestParam("cle") String cle);

    record Parametre(String cle, String valeur) {
    }
}
