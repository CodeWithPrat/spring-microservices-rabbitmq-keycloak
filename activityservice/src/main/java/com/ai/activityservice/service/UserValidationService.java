package com.ai.activityservice.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserValidationService {

    private final WebClient userServiceWebClient;

    public Boolean validateUser(String userId) {
        try {
            return userServiceWebClient.get()
                    .uri("api/users/{userId}/validate", userId)
                    .retrieve()
                    .bodyToMono(Boolean.class)
                    .onErrorReturn(false) 
                    .block();
        } catch (WebClientResponseException e) {
        	HttpStatus status = HttpStatus.valueOf(e.getStatusCode().value());

            if (status == HttpStatus.NOT_FOUND) {
                log.error("User not found: {}", userId);
                throw new RuntimeException("User Not Found: " + userId);
            } else if (status == HttpStatus.UNAUTHORIZED) {
                log.warn("Unauthorized access attempt for userId: {}", userId);
            } else if (status == HttpStatus.FORBIDDEN) {
                log.warn("Forbidden access for userId: {}", userId);
            } else if (status.is5xxServerError()) {
                log.error("User service server error for userId: {} - {}", userId, e.getMessage());
            } else {
                log.error("Unexpected error validating userId: {} - {}", userId, e.getMessage());
            }
        } catch (Exception e) {
            log.error("Unexpected exception occurred while validating userId: {}", userId, e);
        }
        return false;
    }
}

