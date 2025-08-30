package com.codeanalysis.codereview.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class GitHubApiService {
    
    private final WebClient webClient = WebClient.builder()
            .baseUrl("https://api.github.com")
            .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
            .defaultHeader(HttpHeaders.USER_AGENT, "CodeReviewPlatform/1.0")
            .build();
    
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${spring.security.oauth2.client.registration.github.client-id}")
    private String clientId;

    @Value("${spring.security.oauth2.client.registration.github.client-secret}")
    private String clientSecret;

    public Flux<Map<String, Object>> fetchUserRepositories(String accessToken) {
        log.info("Fetching repositories for authenticated user");
        
        return webClient.get()
                .uri("/user/repos?sort=updated&per_page=100")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .bodyToMono(String.class)
                .flatMapMany(responseBody -> {
                    try {
                        JsonNode repos = objectMapper.readTree(responseBody);
                        List<Map<String, Object>> repoList = new ArrayList<>();
                        
                        for (JsonNode repo : repos) {
                            Map<String, Object> repoData = new HashMap<>();
                            repoData.put("id", repo.get("id").asLong());
                            repoData.put("name", repo.get("name").asText());
                            repoData.put("fullName", repo.get("full_name").asText());
                            repoData.put("private", repo.get("private").asBoolean());
                            repoData.put("htmlUrl", repo.get("html_url").asText());
                            repoData.put("cloneUrl", repo.get("clone_url").asText());
                            repoData.put("sshUrl", repo.get("ssh_url").asText());
                            repoData.put("defaultBranch", repo.get("default_branch").asText("main"));
                            repoData.put("language", repo.has("language") && !repo.get("language").isNull() 
                                    ? repo.get("language").asText() : "Unknown");
                            repoData.put("description", repo.has("description") && !repo.get("description").isNull() 
                                    ? repo.get("description").asText() : "");
                            repoData.put("updatedAt", repo.get("updated_at").asText());
                            repoData.put("pushedAt", repo.has("pushed_at") && !repo.get("pushed_at").isNull()
                                    ? repo.get("pushed_at").asText() : repo.get("updated_at").asText());
                            
                            // Owner information
                            JsonNode owner = repo.get("owner");
                            Map<String, Object> ownerData = new HashMap<>();
                            ownerData.put("login", owner.get("login").asText());
                            ownerData.put("id", owner.get("id").asLong());
                            ownerData.put("avatarUrl", owner.get("avatar_url").asText());
                            repoData.put("owner", ownerData);
                            
                            // Permissions
                            if (repo.has("permissions")) {
                                JsonNode permissions = repo.get("permissions");
                                Map<String, Object> perms = new HashMap<>();
                                perms.put("admin", permissions.get("admin").asBoolean());
                                perms.put("push", permissions.get("push").asBoolean());
                                perms.put("pull", permissions.get("pull").asBoolean());
                                repoData.put("permissions", perms);
                            }
                            
                            repoList.add(repoData);
                        }
                        
                        return Flux.fromIterable(repoList);
                    } catch (Exception e) {
                        log.error("Error parsing GitHub repositories response", e);
                        return Flux.error(e);
                    }
                })
                .doOnComplete(() -> log.info("Successfully fetched user repositories"))
                .doOnError(error -> log.error("Error fetching repositories: {}", error.getMessage()));
    }

    public Mono<Map<String, Object>> fetchRepository(String owner, String repoName, String accessToken) {
        log.info("Fetching repository details for {}/{}", owner, repoName);
        
        return webClient.get()
                .uri("/repos/{owner}/{repo}", owner, repoName)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .bodyToMono(String.class)
                .map(responseBody -> {
                    try {
                        JsonNode repoNode = objectMapper.readTree(responseBody);
                        Map<String, Object> repoData = new HashMap<>();
                        
                        repoData.put("id", repoNode.get("id").asLong());
                        repoData.put("name", repoNode.get("name").asText());
                        repoData.put("fullName", repoNode.get("full_name").asText());
                        repoData.put("private", repoNode.get("private").asBoolean());
                        repoData.put("htmlUrl", repoNode.get("html_url").asText());
                        repoData.put("cloneUrl", repoNode.get("clone_url").asText());
                        repoData.put("sshUrl", repoNode.get("ssh_url").asText());
                        repoData.put("defaultBranch", repoNode.get("default_branch").asText("main"));
                        repoData.put("language", repoNode.has("language") && !repoNode.get("language").isNull()
                                ? repoNode.get("language").asText() : "Unknown");
                        repoData.put("description", repoNode.has("description") && !repoNode.get("description").isNull()
                                ? repoNode.get("description").asText() : "");
                        
                        return repoData;
                    } catch (Exception e) {
                        log.error("Error parsing GitHub repository response", e);
                        throw new RuntimeException("Failed to parse repository data", e);
                    }
                })
                .doOnSuccess(repoData -> log.info("Successfully fetched repository: {}", repoData.get("fullName")))
                .doOnError(error -> log.error("Error fetching repository {}/{}: {}", owner, repoName, error.getMessage()));
    }

    public Mono<Map<String, Object>> fetchUserProfile(String accessToken) {
        log.info("Fetching user profile");
        
        return webClient.get()
                .uri("/user")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .bodyToMono(String.class)
                .map(responseBody -> {
                    try {
                        JsonNode userNode = objectMapper.readTree(responseBody);
                        Map<String, Object> userData = new HashMap<>();
                        
                        userData.put("id", userNode.get("id").asLong());
                        userData.put("login", userNode.get("login").asText());
                        userData.put("name", userNode.has("name") && !userNode.get("name").isNull()
                                ? userNode.get("name").asText() : userNode.get("login").asText());
                        userData.put("email", userNode.has("email") && !userNode.get("email").isNull()
                                ? userNode.get("email").asText() : null);
                        userData.put("avatarUrl", userNode.get("avatar_url").asText());
                        userData.put("htmlUrl", userNode.get("html_url").asText());
                        userData.put("company", userNode.has("company") && !userNode.get("company").isNull()
                                ? userNode.get("company").asText() : null);
                        userData.put("location", userNode.has("location") && !userNode.get("location").isNull()
                                ? userNode.get("location").asText() : null);
                        
                        return userData;
                    } catch (Exception e) {
                        log.error("Error parsing GitHub user response", e);
                        throw new RuntimeException("Failed to parse user data", e);
                    }
                })
                .doOnSuccess(user -> log.info("Successfully fetched user profile: {}", user.get("login")))
                .doOnError(error -> log.error("Error fetching user profile: {}", error.getMessage()));
    }
}