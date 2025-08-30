package com.codeanalysis.codereview.controller;

import com.codeanalysis.codereview.entity.PullRequest;
import com.codeanalysis.codereview.entity.Repository;
import com.codeanalysis.codereview.entity.ReviewerAssignment;
import com.codeanalysis.codereview.repository.PullRequestRepository;
import com.codeanalysis.codereview.repository.RepositoryRepository;
import com.codeanalysis.codereview.service.CodeAnalysisService;
import com.codeanalysis.codereview.service.ReviewerAssignmentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/pull-requests")
@Slf4j
@RequiredArgsConstructor
public class PullRequestController {
    
    private final PullRequestRepository pullRequestRepository;
    private final RepositoryRepository repositoryRepository;
    private final CodeAnalysisService codeAnalysisService;
    private final ReviewerAssignmentService reviewerAssignmentService;

    @GetMapping
    public Mono<ResponseEntity<Page<PullRequest>>> getPullRequests(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long repositoryId) {
        
        return Mono.fromCallable(() -> {
            Pageable pageable = PageRequest.of(page, size, 
                Sort.by(Sort.Direction.DESC, "createdAt"));
            
            Page<PullRequest> pullRequests = pullRequestRepository.findAll(pageable);
            return ResponseEntity.ok(pullRequests);
        });
    }

    @GetMapping("/{id}")
    public Mono<ResponseEntity<PullRequest>> getPullRequest(@PathVariable Long id) {
        return Mono.fromCallable(() -> {
            PullRequest pr = pullRequestRepository.findByIdWithAnalysisResults(id)
                    .orElseThrow(() -> new RuntimeException("Pull request not found"));
            return ResponseEntity.ok(pr);
        });
    }

    @GetMapping("/{id}/reviewers")
    public Mono<ResponseEntity<PullRequest>> getPullRequestWithReviewers(@PathVariable Long id) {
        return Mono.fromCallable(() -> {
            PullRequest pr = pullRequestRepository.findByIdWithReviewers(id)
                    .orElseThrow(() -> new RuntimeException("Pull request not found"));
            return ResponseEntity.ok(pr);
        });
    }

    @PostMapping("/{id}/analyze")
    public Mono<ResponseEntity<String>> triggerAnalysis(@PathVariable Long id) {
        return Mono.fromCallable(() -> {
            PullRequest pr = pullRequestRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Pull request not found"));
            return pr;
        })
        .flatMap(codeAnalysisService::analyzePullRequest)
        .map(result -> ResponseEntity.ok("Analysis triggered successfully"))
        .onErrorResume(error -> {
            log.error("Failed to trigger analysis for PR {}", id, error);
            return Mono.just(ResponseEntity.badRequest().body("Failed to trigger analysis"));
        });
    }

    @PostMapping("/{id}/assign-reviewers")
    public Flux<ReviewerAssignment> assignReviewers(@PathVariable Long id) {
        return Mono.fromCallable(() -> {
            PullRequest pr = pullRequestRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Pull request not found"));
            return pr;
        })
        .flatMapMany(reviewerAssignmentService::assignReviewers);
    }

    @PostMapping("/{prId}/reviewers/{userId}")
    public Mono<ResponseEntity<ReviewerAssignment>> manualAssignReviewer(
            @PathVariable Long prId,
            @PathVariable Long userId,
            @RequestParam(required = false) String reason) {
        
        return reviewerAssignmentService.manualAssignment(prId, userId, reason)
                .map(ResponseEntity::ok)
                .onErrorResume(error -> {
                    log.error("Failed to assign reviewer manually", error);
                    return Mono.just(ResponseEntity.badRequest().build());
                });
    }

    @PutMapping("/assignments/{assignmentId}/complete")
    public Mono<ResponseEntity<String>> completeReview(
            @PathVariable Long assignmentId,
            @RequestParam ReviewerAssignment.ReviewStatus status) {
        
        return reviewerAssignmentService.completeReview(assignmentId, status)
                .then(Mono.just(ResponseEntity.ok("Review completed")))
                .onErrorResume(error -> {
                    log.error("Failed to complete review", error);
                    return Mono.just(ResponseEntity.badRequest().body("Failed to complete review"));
                });
    }
}