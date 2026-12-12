package com.writelikeme.service;

import com.writelikeme.dto.GenerateRequest;
import com.writelikeme.dto.GenerateResponse;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AiEngineService {
    private final RestClient restClient;
    @NonNull private final String engineUrl;

    public AiEngineService(
            RestClient.Builder builder,
            @Value("${app.ai-engine-url:http://localhost:8000}") @NonNull String engineUrl) {
        this.engineUrl = engineUrl.endsWith("/")
                ? engineUrl.substring(0, engineUrl.length() - 1)
                : engineUrl;
        this.restClient = builder.baseUrl(this.engineUrl).build();
    }

    public GenerateResponse generate(GenerateRequest request) {
        if (request == null || request.text() == null || request.text().isBlank()) {
            throw new IllegalArgumentException("Assignment text is required.");
        }
        try {
            GenerateResponse response = restClient.post()
                    .uri("/api/generate")
                    .body(request)
                    .retrieve()
                    .body(GenerateResponse.class);
            if (response == null) {
                throw new IllegalStateException("AI engine returned an empty response.");
            }
            return new GenerateResponse(
                    response.id(),
                    engineUrl + response.previewUrl(),
                    engineUrl + response.pdfUrl(),
                    response.pageCount(),
                    response.notice());
        } catch (RestClientResponseException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "AI engine rejected the generation request: " + exception.getStatusText(),
                    exception);
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI engine is unavailable. Start the Python service on port 8000.",
                    exception);
        }
    }
}
