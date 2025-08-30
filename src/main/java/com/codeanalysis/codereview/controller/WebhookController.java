package com.codeanalysis.codereview.controller;

import com.codeanalysis.codereview.service.WebhookService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.Map;

@RestController
@RequestMapping("/webhooks")
@Slf4j
@RequiredArgsConstructor
public class WebhookController {
    
    private final WebhookService webhookService;
    
    @Value("${app.git.webhook-secret}")
    private String webhookSecret;

    @PostMapping("/github")
    public Mono<ResponseEntity<String>> handleGitHubWebhook(
            @RequestHeader(value = "X-Hub-Signature-256", required = false) String signature,
            @RequestHeader(value = "X-GitHub-Event") String event,
            @RequestBody Map<String, Object> payload) {
        
        log.info("Received GitHub webhook: event={}", event);
        
        return validateSignature(payload.toString(), signature)
                .flatMap(isValid -> {
                    if (!isValid) {
                        log.warn("Invalid webhook signature");
                        return Mono.just(ResponseEntity.status(401).body("Invalid signature"));
                    }
                    
                    return webhookService.processGitHubWebhook(event, payload)
                            .map(result -> ResponseEntity.ok("Webhook processed successfully"))
                            .onErrorResume(error -> {
                                log.error("Failed to process webhook", error);
                                return Mono.just(ResponseEntity.status(500).body("Webhook processing failed"));
                            });
                });
    }
    
    private Mono<Boolean> validateSignature(String payload, String signature) {
        if (signature == null || webhookSecret == null) {
            log.debug("Skipping signature validation - signature or secret not provided");
            return Mono.just(true); // Allow for testing
        }
        
        return Mono.fromCallable(() -> {
            try {
                Mac mac = Mac.getInstance("HmacSHA256");
                SecretKeySpec keySpec = new SecretKeySpec(webhookSecret.getBytes(), "HmacSHA256");
                mac.init(keySpec);
                
                byte[] hash = mac.doFinal(payload.getBytes());
                StringBuilder hexString = new StringBuilder();
                for (byte b : hash) {
                    String hex = Integer.toHexString(0xff & b);
                    if (hex.length() == 1) {
                        hexString.append('0');
                    }
                    hexString.append(hex);
                }
                
                String expectedSignature = "sha256=" + hexString.toString();
                return expectedSignature.equals(signature);
                
            } catch (NoSuchAlgorithmException | InvalidKeyException e) {
                log.error("Failed to validate webhook signature", e);
                return false;
            }
        });
    }
}