package com.codeanalysis.codereview.controller;

import com.codeanalysis.codereview.entity.Repository;
import com.codeanalysis.codereview.entity.User;
import com.codeanalysis.codereview.repository.RepositoryRepository;
import com.codeanalysis.codereview.repository.UserRepository;
import com.codeanalysis.codereview.service.GitHubService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/github")
@RequiredArgsConstructor
@Slf4j
public class GitHubController {
    
    private final GitHubService gitHubService;
    private final RepositoryRepository repositoryRepository;
    private final UserRepository userRepository;
    
    @GetMapping("/user")
    public Mono<ResponseEntity<Map<String, Object>>> getUserInfo(@AuthenticationPrincipal OAuth2User principal) {
        if (principal == null) {
            return Mono.just(ResponseEntity.status(401).build());
        }
        
        String accessToken = principal.getAttribute("access_token");
        if (accessToken == null) {
            log.warn("No access token found for user: {}", (Object) principal.getAttribute("login"));
            return Mono.just(ResponseEntity.status(401).build());
        }
        
        return gitHubService.getUserInfo(accessToken)
                .map(ResponseEntity::ok)
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
    
    @GetMapping("/repositories")
    public Flux<Map<String, Object>> getUserRepositories(@AuthenticationPrincipal OAuth2User principal) {
        if (principal == null) {
            return Flux.empty();
        }
        
        String accessToken = principal.getAttribute("access_token");
        if (accessToken == null) {
            log.warn("No access token found for user: {}", (Object) principal.getAttribute("login"));
            return Flux.empty();
        }
        
        return gitHubService.getUserRepositories(accessToken);
    }
    
    @PostMapping("/sync-repositories")
    public Mono<ResponseEntity<String>> syncRepositories(@AuthenticationPrincipal OAuth2User principal) {
        if (principal == null) {
            return Mono.just(ResponseEntity.status(401).build());
        }
        
        String accessToken = principal.getAttribute("access_token");
        String githubLogin = principal.getAttribute("login");
        
        if (accessToken == null || githubLogin == null) {
            return Mono.just(ResponseEntity.status(401).body("Missing GitHub authentication"));
        }
        
        return gitHubService.getUserRepositories(accessToken)
                .map(this::convertToRepository)
                .collectList()
                .flatMap(repositories -> {
                    try {
                        List<Repository> savedRepos = repositoryRepository.saveAll(repositories);
                        log.info("Synced {} repositories for user: {}", savedRepos.size(), githubLogin);
                        return Mono.just(ResponseEntity.ok("Synced " + savedRepos.size() + " repositories"));
                    } catch (Exception e) {
                        log.error("Failed to save repositories for user: {}", githubLogin, e);
                        return Mono.just(ResponseEntity.status(500).body("Failed to sync repositories"));
                    }
                });
    }
    
    @PostMapping("/repositories/{owner}/{repo}/analyze")
    public Mono<ResponseEntity<String>> analyzeRepository(
            @PathVariable String owner,
            @PathVariable String repo,
            @AuthenticationPrincipal OAuth2User principal) {
        
        if (principal == null) {
            return Mono.just(ResponseEntity.status(401).build());
        }
        
        String accessToken = principal.getAttribute("access_token");
        if (accessToken == null) {
            return Mono.just(ResponseEntity.status(401).body("Missing GitHub authentication"));
        }
        
        return gitHubService.getRepository(owner, repo, accessToken)
                .flatMap(repoData -> {
                    // Here you would trigger the analysis
                    log.info("Analysis requested for repository: {}/{}", owner, repo);
                    return Mono.just(ResponseEntity.ok("Analysis started for " + owner + "/" + repo));
                })
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
    
    private Repository convertToRepository(Map<String, Object> repoData) {
        return Repository.builder()
                .name((String) repoData.get("name"))
                .gitUrl((String) repoData.get("clone_url"))
                .defaultBranch((String) repoData.get("default_branch"))
                .status(Repository.RepositoryStatus.ACTIVE)
                .createdAt(LocalDateTime.now())
                .build();
    }
}