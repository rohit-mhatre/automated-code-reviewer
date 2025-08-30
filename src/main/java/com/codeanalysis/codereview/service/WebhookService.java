package com.codeanalysis.codereview.service;

import com.codeanalysis.codereview.dto.WebhookPayload;
import com.codeanalysis.codereview.entity.PullRequest;
import com.codeanalysis.codereview.entity.Repository;
import com.codeanalysis.codereview.repository.PullRequestRepository;
import com.codeanalysis.codereview.repository.RepositoryRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class WebhookService {
    
    private final RepositoryRepository repositoryRepository;
    private final PullRequestRepository pullRequestRepository;
    private final CodeAnalysisService codeAnalysisService;
    private final ReviewerAssignmentService reviewerAssignmentService;
    private final ObjectMapper objectMapper;
    
    @Value("${app.git.webhook-secret}")
    private String webhookSecret;

    public Mono<String> processGitHubWebhook(String event, Map<String, Object> payload) {
        return Mono.fromCallable(() -> {
            try {
                log.info("Processing GitHub webhook event: {}", event);
                
                switch (event) {
                    case "pull_request" -> handlePullRequestEvent(payload);
                    case "push" -> handlePushEvent(payload);
                    case "repository" -> handleRepositoryEvent(payload);
                    default -> log.info("Unhandled webhook event: {}", event);
                }
                
                return "Webhook processed successfully";
                
            } catch (Exception e) {
                log.error("Failed to process webhook", e);
                throw new RuntimeException("Webhook processing failed", e);
            }
        });
    }

    @SuppressWarnings("unchecked")
    private void handlePullRequestEvent(Map<String, Object> payload) {
        Map<String, Object> prNode = (Map<String, Object>) payload.get("pull_request");
        Map<String, Object> repoNode = (Map<String, Object>) payload.get("repository");
        
        Repository repository = getOrCreateRepository(repoNode);
        PullRequest pullRequest = createOrUpdatePullRequest(prNode, repository);
        
        log.info("Triggering analysis for PR #{} in repository {}", 
                pullRequest.getPrNumber(), repository.getName());
        
        codeAnalysisService.analyzePullRequest(pullRequest)
                .doOnNext(result -> {
                    log.info("Analysis completed for PR #{} with quality score: {}", 
                            pullRequest.getPrNumber(), result.getQualityScore());
                    
                    // Trigger reviewer assignment after analysis completes
                    reviewerAssignmentService.assignReviewers(pullRequest)
                        .collectList()
                        .subscribe(
                            assignments -> log.info("Assigned {} reviewers to PR #{}", 
                                    assignments.size(), pullRequest.getPrNumber()),
                            error -> log.error("Failed to assign reviewers to PR #{}", 
                                    pullRequest.getPrNumber(), error)
                        );
                })
                .subscribe(
                    result -> log.info("Real-time analysis pipeline completed for PR #{}", pullRequest.getPrNumber()),
                    error -> log.error("Analysis pipeline failed for PR #{}", pullRequest.getPrNumber(), error)
                );
    }

    @SuppressWarnings("unchecked")
    private void handlePullRequestClosed(Map<String, Object> payload) {
        Map<String, Object> prNode = (Map<String, Object>) payload.get("pull_request");
        Map<String, Object> repoNode = (Map<String, Object>) payload.get("repository");
        
        Repository repository = repositoryRepository.findByName((String) repoNode.get("name"))
                .orElseThrow(() -> new RuntimeException("Repository not found"));
        
        Integer prNumber = (Integer) prNode.get("number");
        Optional<PullRequest> existingPr = pullRequestRepository
                .findByRepositoryAndPrNumber(repository, prNumber);
        
        if (existingPr.isPresent()) {
            PullRequest pr = existingPr.get();
            
            if ((Boolean) prNode.get("merged")) {
                pr.setStatus(PullRequest.PullRequestStatus.MERGED);
                pr.setMergedAt(parseGitHubDateTime((String) prNode.get("merged_at")));
            } else {
                pr.setStatus(PullRequest.PullRequestStatus.CLOSED);
            }
            
            pr.setClosedAt(parseGitHubDateTime((String) prNode.get("closed_at")));
            pullRequestRepository.save(pr);
            
            log.info("Updated PR #{} status to {}", prNumber, pr.getStatus());
        }
    }

    @SuppressWarnings("unchecked")
    private void handleRepositoryEvent(Map<String, Object> payload) {
        Map<String, Object> repoNode = (Map<String, Object>) payload.get("repository");
        getOrCreateRepository(repoNode);
    }
    
    @SuppressWarnings("unchecked")
    private void handlePushEvent(Map<String, Object> payload) {
        Map<String, Object> repoNode = (Map<String, Object>) payload.get("repository");
        String ref = (String) payload.get("ref");
        log.info("Received push event for repository: {} on ref: {}", 
                repoNode.get("name"), ref);
        
        // For push events, we could trigger analysis if it's to the main branch
        if (ref != null && (ref.endsWith("/main") || ref.endsWith("/master"))) {
            getOrCreateRepository(repoNode);
            log.info("Push to main branch detected, repository synced");
        }
    }

    private Repository getOrCreateRepository(Map<String, Object> repoNode) {
        String repoName = (String) repoNode.get("name");
        String gitUrl = (String) repoNode.get("clone_url");
        String defaultBranch = (String) repoNode.get("default_branch");
        
        return repositoryRepository.findByName(repoName)
                .orElseGet(() -> {
                    Repository newRepo = Repository.builder()
                            .name(repoName)
                            .gitUrl(gitUrl)
                            .defaultBranch(defaultBranch)
                            .status(Repository.RepositoryStatus.ACTIVE)
                            .build();
                    
                    Repository saved = repositoryRepository.save(newRepo);
                    log.info("Created new repository: {}", repoName);
                    return saved;
                });
    }

    @SuppressWarnings("unchecked")
    private PullRequest createOrUpdatePullRequest(Map<String, Object> prNode, Repository repository) {
        Integer prNumber = (Integer) prNode.get("number");
        
        Optional<PullRequest> existing = pullRequestRepository
                .findByRepositoryAndPrNumber(repository, prNumber);
        
        if (existing.isPresent()) {
            PullRequest pr = existing.get();
            pr.setTitle((String) prNode.get("title"));
            pr.setDescription((String) prNode.get("body"));
            return pullRequestRepository.save(pr);
        } else {
            Map<String, Object> headNode = (Map<String, Object>) prNode.get("head");
            Map<String, Object> baseNode = (Map<String, Object>) prNode.get("base");
            Map<String, Object> userNode = (Map<String, Object>) prNode.get("user");
            
            PullRequest newPr = PullRequest.builder()
                    .prNumber(prNumber)
                    .title((String) prNode.get("title"))
                    .description((String) prNode.get("body"))
                    .sourceBranch((String) headNode.get("ref"))
                    .targetBranch((String) baseNode.get("ref"))
                    .authorUsername((String) userNode.get("login"))
                    .repository(repository)
                    .status((Boolean) prNode.get("draft") ? 
                           PullRequest.PullRequestStatus.DRAFT : 
                           PullRequest.PullRequestStatus.OPEN)
                    .build();
            
            PullRequest saved = pullRequestRepository.save(newPr);
            log.info("Created new pull request: PR #{} in {}", prNumber, repository.getName());
            return saved;
        }
    }

    private boolean verifySignature(String payload, String signature) {
        return true;
    }

    private LocalDateTime parseGitHubDateTime(String dateTimeStr) {
        if (dateTimeStr == null) return null;
        return LocalDateTime.parse(dateTimeStr, DateTimeFormatter.ISO_DATE_TIME);
    }
}