package com.codeanalysis.codereview.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class GitHubService {
    
    @Value("${spring.security.oauth2.client.registration.github.client-id}")
    private String clientId;
    
    @Value("${spring.security.oauth2.client.registration.github.client-secret}")
    private String clientSecret;
    
    private final WebClient webClient = WebClient.builder()
            .baseUrl("https://api.github.com")
            .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
            .defaultHeader(HttpHeaders.USER_AGENT, "CodeReview-Platform")
            .build();

    @SuppressWarnings("unchecked")
    public Flux<Map<String, Object>> getUserRepositories(String accessToken) {
        log.info("Fetching user repositories from GitHub");
        
        return webClient.get()
                .uri("/user/repos?type=all&sort=updated&per_page=100")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .bodyToFlux(Map.class)
                .map(repo -> (Map<String, Object>) repo)
                .doOnNext(repo -> log.debug("Found repository: {}", repo.get("name")))
                .onErrorResume(error -> {
                    log.error("Failed to fetch repositories from GitHub", error);
                    return Flux.empty();
                });
    }
    
    @SuppressWarnings("unchecked")
    public Mono<Map<String, Object>> getRepository(String owner, String repo, String accessToken) {
        log.info("Fetching repository details for {}/{}", owner, repo);
        
        return webClient.get()
                .uri("/repos/{owner}/{repo}", owner, repo)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .bodyToMono(Map.class)
                .map(repoData -> (Map<String, Object>) repoData)
                .doOnNext(repoData -> log.debug("Repository details retrieved: {}", repoData.get("name")))
                .onErrorResume(error -> {
                    log.error("Failed to fetch repository {}/{} from GitHub", owner, repo, error);
                    return Mono.empty();
                });
    }
    
    @SuppressWarnings("unchecked")
    public Flux<Map<String, Object>> getPullRequests(String owner, String repo, String accessToken) {
        log.info("Fetching pull requests for {}/{}", owner, repo);
        
        return webClient.get()
                .uri("/repos/{owner}/{repo}/pulls?state=all&sort=updated&per_page=100", owner, repo)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .bodyToFlux(Map.class)
                .map(pr -> (Map<String, Object>) pr)
                .doOnNext(pr -> log.debug("Found PR #{}: {}", pr.get("number"), pr.get("title")))
                .onErrorResume(error -> {
                    log.error("Failed to fetch pull requests for {}/{}", owner, repo, error);
                    return Flux.empty();
                });
    }
    
    @SuppressWarnings("unchecked")
    public Mono<Map<String, Object>> getUserInfo(String accessToken) {
        log.info("Fetching user info from GitHub");
        
        return webClient.get()
                .uri("/user")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .bodyToMono(Map.class)
                .map(user -> (Map<String, Object>) user)
                .doOnNext(user -> log.debug("User info retrieved: {}", user.get("login")))
                .onErrorResume(error -> {
                    log.error("Failed to fetch user info from GitHub", error);
                    return Mono.empty();
                });
    }
}