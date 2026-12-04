package com.upbunify.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.upbunify.model.Filter;
import com.upbunify.repository.FilterRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;

/**
 * Trimite imaginile către serviciul .NET de filtre (imageProcessor).
 * Serviciul e opțional: dacă nu răspunde, imaginea se publică fără filtru.
 */
@Service
public class ImageEditService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ImageEditService.class);
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(2);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(5);

    private final RestClient restClient = createRestClient();
    private final FilterRepository filterRepository;

    @Value("${filter.api.url}")
    private String url;

    public ImageEditService(FilterRepository filterRepository) {
        this.filterRepository = filterRepository;
    }

    /**
     * Aplică filtrul pe imaginea din memorie.
     *
     * @return imaginea filtrată, sau imaginea originală dacă filtrul e "None"
     *         ori dacă serviciul de filtre nu e disponibil
     * @throws IllegalArgumentException dacă filtrul nu există
     */
    // Fără @Transactional: tranzacția ar ține o conexiune la baza de date cât așteaptă serviciul .NET (până la 7 s).
    public byte[] applyFilter(byte[] imageBytes, Integer filterId) {
        Filter filter = filterRepository.findById(filterId.longValue())
                .orElseThrow(() -> new IllegalArgumentException("Filter with id = " + filterId + " not found"));
        if ("none".equalsIgnoreCase(filter.getName())) {
            return imageBytes;
        }

        MultipartBodyBuilder body = new MultipartBodyBuilder();
        body.part("image", new ByteArrayResource(imageBytes) {
            @Override
            public String getFilename() {
                return "image.jpg";
            }
        }).contentType(MediaType.IMAGE_JPEG);
        body.part("filter", filter.getName());

        try {
            byte[] filteredBytes = restClient.post()
                    .uri(url)
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body.build())
                    .retrieve()
                    .body(byte[].class);
            if (filteredBytes == null || filteredBytes.length == 0) {
                LOGGER.warn("Image filter service returned an empty image for filter {}; using the original", filter.getName());
                return imageBytes;
            }
            filterRepository.incrementUsageCount(filterId.longValue());
            return filteredBytes;
        } catch (RestClientException exception) {
            LOGGER.warn("Image filter service unavailable ({}); publishing the image without filter {}",
                    exception.getMessage(), filter.getName());
            return imageBytes;
        }
    }

    private static RestClient createRestClient() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(CONNECT_TIMEOUT);
        requestFactory.setReadTimeout(READ_TIMEOUT);
        return RestClient.builder().requestFactory(requestFactory).build();
    }
}
