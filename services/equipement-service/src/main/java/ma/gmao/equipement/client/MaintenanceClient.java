package ma.gmao.equipement.client;

import java.util.List;

import ma.gmao.equipement.dto.HistoriquePannesDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient("maintenance-service")
public interface MaintenanceClient {

    @GetMapping("/internal/pannes")
    List<HistoriquePannesDto.Panne> pannes(@RequestParam("equipementId") Long equipementId);
}
