package mn.hospital.stock.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.Map;
import java.util.UUID;

/**
 * medicine-service руу REST дуудлага хийдэг клиент.
 * Эм бүртгэлтэй эсэхийг шалгана.
 */
@Component
@Slf4j
public class MedicineClient {

    private final RestTemplate restTemplate;
    private final String medicineServiceUrl;

    public MedicineClient(@Value("${medicine.service.url}") String medicineServiceUrl) {
        this.restTemplate = new RestTemplate();
        this.medicineServiceUrl = medicineServiceUrl;
    }

    /**
     * Эм байгаа эсэхийг шалгаж, нэрийг буцаана.
     * 
     * @throws ResourceNotFoundInServiceException эм олдоогүй үед
     * @throws ServiceUnavailableException        сервис хүрэлцэхгүй үед
     */
    public MedicineInfo getMedicine(UUID medicineId) {
        String url = medicineServiceUrl + "/medicines/" + medicineId;
        try {
            ResponseEntity<Map> response = restTemplate.getForEntity(url, Map.class);
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                Map body = response.getBody();
                return new MedicineInfo(
                        UUID.fromString((String) body.get("id")),
                        (String) body.get("name"),
                        (String) body.get("unit"));
            }
            throw new ServiceUnavailableException("medicine-service хариу буруу буллаа");
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResourceNotFoundInServiceException("Эм олдсонгүй: " + medicineId);
        } catch (RestClientException e) {
            log.error("medicine-service холбогдож чадсангүй: {}", e.getMessage());
            throw new ServiceUnavailableException(
                    "medicine-service боломжгүй байна. Дахин оролдоно уу.");
        }
    }

    public record MedicineInfo(UUID id, String name, String unit) {
    }

    public static class ResourceNotFoundInServiceException extends RuntimeException {
        public ResourceNotFoundInServiceException(String msg) {
            super(msg);
        }
    }

    public static class ServiceUnavailableException extends RuntimeException {
        public ServiceUnavailableException(String msg) {
            super(msg);
        }
    }
}
