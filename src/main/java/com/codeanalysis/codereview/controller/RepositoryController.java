package com.codeanalysis.codereview.controller;

import com.codeanalysis.codereview.entity.Repository;
import com.codeanalysis.codereview.entity.User;
import com.codeanalysis.codereview.repository.RepositoryRepository;
import com.codeanalysis.codereview.service.GitService;
import com.codeanalysis.codereview.service.GitHubUserService;
import com.codeanalysis.codereview.service.RepositorySyncService;
import com.codeanalysis.codereview.service.GitHubApiService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.user.OAuth2User;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/api/repositories")
@Slf4j
@RequiredArgsConstructor
public class RepositoryController {
    
    private final RepositoryRepository repositoryRepository;
    private final GitService gitService;
    private final RepositorySyncService repositorySyncService;
    private final GitHubUserService gitHubUserService;
    private final GitHubApiService gitHubApiService;

    @GetMapping
    public Mono<ResponseEntity<Page<Repository>>> getRepositories(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search) {
        
        return Mono.fromCallable(() -> {
            Pageable pageable = PageRequest.of(page, size, 
                Sort.by(Sort.Direction.DESC, "createdAt"));
            
            Page<Repository> repositories;
            if (search != null && !search.trim().isEmpty()) {
                List<Repository> searchResults = repositoryRepository.searchRepositories(search);
                repositories = new org.springframework.data.domain.PageImpl<>(searchResults, pageable, searchResults.size());
            } else {
                repositories = repositoryRepository.findAll(pageable);
            }
            
            return ResponseEntity.ok(repositories);
        });
    }

    @GetMapping("/{id}")
    public Mono<ResponseEntity<Repository>> getRepository(@PathVariable Long id) {
        return Mono.fromCallable(() -> {
            Repository repository = repositoryRepository.findByIdWithMetrics(id)
                    .orElseThrow(() -> new RuntimeException("Repository not found"));
            return ResponseEntity.ok(repository);
        });
    }

    @PostMapping
    public Mono<ResponseEntity<Repository>> createRepository(@RequestBody Repository repository) {
        return Mono.fromCallable(() -> {
            if (repositoryRepository.findByGitUrl(repository.getGitUrl()).isPresent()) {
                throw new RuntimeException("Repository with this Git URL already exists");
            }
            
            Repository saved = repositoryRepository.save(repository);
            log.info("Created repository: {}", saved.getName());
            return ResponseEntity.ok(saved);
        })
        .onErrorResume(error -> {
            log.error("Failed to create repository", error);
            return Mono.just(ResponseEntity.badRequest().build());
        });
    }

    @PutMapping("/{id}")
    public Mono<ResponseEntity<Repository>> updateRepository(
            @PathVariable Long id, 
            @RequestBody Repository repositoryUpdate) {
        
        return Mono.fromCallable(() -> {
            Repository existing = repositoryRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Repository not found"));
            
            existing.setName(repositoryUpdate.getName());
            existing.setGitUrl(repositoryUpdate.getGitUrl());
            existing.setDefaultBranch(repositoryUpdate.getDefaultBranch());
            existing.setStatus(repositoryUpdate.getStatus());
            
            Repository saved = repositoryRepository.save(existing);
            log.info("Updated repository: {}", saved.getName());
            return ResponseEntity.ok(saved);
        })
        .onErrorResume(error -> {
            log.error("Failed to update repository {}", id, error);
            return Mono.just(ResponseEntity.badRequest().build());
        });
    }

    @DeleteMapping("/{id}")
    public Mono<ResponseEntity<Void>> deleteRepository(@PathVariable Long id) {
        return Mono.fromRunnable(() -> {
            if (!repositoryRepository.existsById(id)) {
                throw new RuntimeException("Repository not found");
            }
            
            repositoryRepository.deleteById(id);
            log.info("Deleted repository with id: {}", id);
        })
        .then(Mono.just(ResponseEntity.ok().<Void>build()))
        .onErrorResume(error -> {
            log.error("Failed to delete repository {}", id, error);
            return Mono.just(ResponseEntity.badRequest().build());
        });
    }

    @PostMapping("/{id}/clone")
    public Mono<ResponseEntity<String>> cloneRepository(@PathVariable Long id) {
        return Mono.fromCallable(() -> {
            Repository repository = repositoryRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Repository not found"));
            return repository;
        })
        .flatMap(repo -> gitService.cloneRepository(repo.getGitUrl(), repo.getName()))
        .map(path -> ResponseEntity.ok("Repository cloned to: " + path))
        .onErrorResume(error -> {
            log.error("Failed to clone repository {}", id, error);
            return Mono.just(ResponseEntity.badRequest().body("Failed to clone repository"));
        });
    }

    // GitHub Integration Endpoints
    
    @PostMapping("/github/sync")
    public Flux<Repository> syncGitHubRepositories(
            @AuthenticationPrincipal OAuth2User oauth2User) {
        
        if (oauth2User == null) {
            return Flux.error(new RuntimeException("OAuth2 authentication required"));
        }
        
        return gitHubUserService.findByGithubId(oauth2User.getName())
                .flatMapMany(user -> {
                    String accessToken = oauth2User.getAttribute("access_token");
                    if (accessToken == null) {
                        return Flux.error(new RuntimeException("No access token available"));
                    }
                    return repositorySyncService.syncUserRepositories(accessToken, user);
                })
                .switchIfEmpty(Flux.error(new RuntimeException("User not found")));
    }
    
    @GetMapping("/github/repositories")
    public Flux<Map<String, Object>> getGitHubRepositories(
            @AuthenticationPrincipal OAuth2User oauth2User) {
        
        if (oauth2User == null) {
            return Flux.error(new RuntimeException("OAuth2 authentication required"));
        }
        
        String accessToken = oauth2User.getAttribute("access_token");
        if (accessToken == null) {
            return Flux.error(new RuntimeException("No access token available"));
        }
        
        return gitHubApiService.fetchUserRepositories(accessToken);
    }
    
    @PostMapping("/github/sync/{owner}/{repo}")
    public Mono<ResponseEntity<Repository>> syncSingleRepository(
            @PathVariable String owner,
            @PathVariable String repo,
            @AuthenticationPrincipal OAuth2User oauth2User) {
        
        if (oauth2User == null) {
            return Mono.just(ResponseEntity.status(401).build());
        }
        
        return gitHubUserService.findByGithubId(oauth2User.getName())
                .flatMap(user -> {
                    String accessToken = oauth2User.getAttribute("access_token");
                    if (accessToken == null) {
                        return Mono.error(new RuntimeException("No access token available"));
                    }
                    return repositorySyncService.syncSingleRepositoryByName(owner, repo, accessToken, user);
                })
                .map(ResponseEntity::ok)
                .switchIfEmpty(Mono.just(ResponseEntity.notFound().build()))
                .onErrorResume(error -> {
                    log.error("Failed to sync repository {}/{}", owner, repo, error);
                    return Mono.just(ResponseEntity.badRequest().build());
                });
    }
    
    @GetMapping("/github/sync/status")
    public Mono<ResponseEntity<Map<String, Object>>> getSyncStatus(
            @AuthenticationPrincipal OAuth2User oauth2User) {
        
        if (oauth2User == null) {
            return Mono.just(ResponseEntity.status(401).build());
        }
        
        return gitHubUserService.findByGithubId(oauth2User.getName())
                .flatMap(repositorySyncService::getRepositorySyncStatus)
                .map(ResponseEntity::ok)
                .switchIfEmpty(Mono.just(ResponseEntity.notFound().build()));
    }
    
}