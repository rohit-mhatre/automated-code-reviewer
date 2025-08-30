package com.codeanalysis.codereview.service;

import com.codeanalysis.codereview.entity.Repository;
import com.codeanalysis.codereview.entity.User;
import com.codeanalysis.codereview.repository.RepositoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class RepositorySyncService {
    
    private final RepositoryRepository repositoryRepository;
    private final GitHubApiService gitHubApiService;

    public Flux<Repository> syncUserRepositories(String accessToken, User user) {
        log.info("Starting repository sync for user: {}", user.getUsername());
        
        return gitHubApiService.fetchUserRepositories(accessToken)
                .flatMap(repoData -> syncSingleRepository(repoData, user))
                .doOnComplete(() -> log.info("Repository sync completed for user: {}", user.getUsername()))
                .doOnError(error -> log.error("Repository sync failed for user {}: {}", user.getUsername(), error.getMessage()));
    }

    private Mono<Repository> syncSingleRepository(Map<String, Object> repoData, User user) {
        String fullName = (String) repoData.get("fullName");
        String gitUrl = (String) repoData.get("cloneUrl");
        String defaultBranch = (String) repoData.get("defaultBranch");
        
        return Mono.fromCallable(() -> {
            // Check if repository already exists
            Repository existingRepo = repositoryRepository.findByName(fullName).orElse(null);
            
            if (existingRepo != null) {
                log.debug("Repository {} already exists, updating...", fullName);
                // Update existing repository
                existingRepo.setGitUrl(gitUrl);
                existingRepo.setDefaultBranch(defaultBranch);
                existingRepo.setStatus(Repository.RepositoryStatus.ACTIVE);
                return repositoryRepository.save(existingRepo);
            } else {
                log.debug("Creating new repository: {}", fullName);
                // Create new repository
                Repository newRepo = Repository.builder()
                        .name(fullName)
                        .gitUrl(gitUrl)
                        .defaultBranch(defaultBranch)
                        .status(Repository.RepositoryStatus.ACTIVE)
                        .build();
                return repositoryRepository.save(newRepo);
            }
        })
        .doOnSuccess(repo -> log.debug("Successfully synced repository: {}", repo.getName()))
        .doOnError(error -> log.error("Error syncing repository {}: {}", fullName, error.getMessage()));
    }

    public Mono<Map<String, Object>> getRepositorySyncStatus(User user) {
        return Mono.fromCallable(() -> {
            long totalRepos = repositoryRepository.count();
            long activeRepos = repositoryRepository.countByStatus(Repository.RepositoryStatus.ACTIVE);
            long inactiveRepos = repositoryRepository.countByStatus(Repository.RepositoryStatus.INACTIVE);
            
            return Map.of(
                    "totalRepositories", totalRepos,
                    "activeRepositories", activeRepos,
                    "inactiveRepositories", inactiveRepos,
                    "lastSyncTime", LocalDateTime.now().toString()
            );
        });
    }

    public Mono<Repository> syncSingleRepositoryByName(String owner, String repoName, String accessToken, User user) {
        log.info("Syncing single repository: {}/{}", owner, repoName);
        
        return gitHubApiService.fetchRepository(owner, repoName, accessToken)
                .flatMap(repoData -> syncSingleRepository(repoData, user))
                .doOnSuccess(repo -> log.info("Successfully synced single repository: {}", repo.getName()))
                .doOnError(error -> log.error("Error syncing single repository {}/{}: {}", owner, repoName, error.getMessage()));
    }
}