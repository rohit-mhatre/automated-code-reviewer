package com.codeanalysis.codereview.service;

import com.codeanalysis.codereview.entity.PullRequest;
import com.codeanalysis.codereview.entity.ReviewerAssignment;
import com.codeanalysis.codereview.entity.User;
import com.codeanalysis.codereview.repository.PullRequestRepository;
import com.codeanalysis.codereview.repository.ReviewerAssignmentRepository;
import com.codeanalysis.codereview.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class ReviewerAssignmentService {
    
    private final UserRepository userRepository;
    private final ReviewerAssignmentRepository reviewerAssignmentRepository;
    private final PullRequestRepository pullRequestRepository;
    private final GitService gitService;
    
    private static final int MAX_REVIEWERS_PER_PR = 3;
    private static final int MAX_REVIEWER_WORKLOAD = 5;

    public Flux<ReviewerAssignment> assignReviewers(PullRequest pullRequest) {
        log.info("Assigning reviewers for PR #{}", pullRequest.getPrNumber());
        
        return gitService.cloneRepository(
                pullRequest.getRepository().getGitUrl(),
                pullRequest.getRepository().getName()
            )
            .flatMap(repoPath -> gitService.detectTechnologies(repoPath))
            .flatMapMany(technologies -> {
                Set<String> techSet = Set.copyOf(technologies);
                return assignReviewersByExpertise(pullRequest, techSet)
                    .switchIfEmpty(assignReviewersRoundRobin(pullRequest));
            });
    }

    private Flux<ReviewerAssignment> assignReviewersByExpertise(PullRequest pullRequest, Set<String> technologies) {
        return Flux.fromIterable(userRepository.findReviewersByExpertise(technologies))
            .filter(user -> !user.getUsername().equals(pullRequest.getAuthorUsername()))
            .filter(user -> user.getCurrentReviewWorkload() < MAX_REVIEWER_WORKLOAD)
            .take(MAX_REVIEWERS_PER_PR)
            .map(user -> createReviewerAssignment(
                pullRequest, 
                user, 
                ReviewerAssignment.AssignmentType.EXPERTISE_BASED,
                calculateExpertiseConfidence(user, technologies)
            ))
            .map(reviewerAssignmentRepository::save)
            .doOnNext(assignment -> {
                User reviewer = assignment.getReviewer();
                reviewer.setCurrentReviewWorkload(reviewer.getCurrentReviewWorkload() + 1);
                userRepository.save(reviewer);
                log.info("Assigned reviewer {} to PR #{} (expertise-based)", 
                        reviewer.getUsername(), pullRequest.getPrNumber());
            });
    }

    private Flux<ReviewerAssignment> assignReviewersRoundRobin(PullRequest pullRequest) {
        return Flux.fromIterable(userRepository.findAvailableReviewers(MAX_REVIEWER_WORKLOAD))
            .filter(user -> !user.getUsername().equals(pullRequest.getAuthorUsername()))
            .sort(Comparator.comparing(User::getCurrentReviewWorkload)
                    .thenComparing(user -> user.getAverageReviewTimeHours() != null ? 
                                          user.getAverageReviewTimeHours() : Double.MAX_VALUE))
            .take(MAX_REVIEWERS_PER_PR)
            .map(user -> createReviewerAssignment(
                pullRequest, 
                user, 
                ReviewerAssignment.AssignmentType.ROUND_ROBIN,
                0.5
            ))
            .map(reviewerAssignmentRepository::save)
            .doOnNext(assignment -> {
                User reviewer = assignment.getReviewer();
                reviewer.setCurrentReviewWorkload(reviewer.getCurrentReviewWorkload() + 1);
                userRepository.save(reviewer);
                log.info("Assigned reviewer {} to PR #{} (round-robin)", 
                        reviewer.getUsername(), pullRequest.getPrNumber());
            });
    }

    public Mono<ReviewerAssignment> manualAssignment(Long pullRequestId, Long reviewerId, String reason) {
        return Mono.fromCallable(() -> {
            PullRequest pr = pullRequestRepository.findById(pullRequestId)
                    .orElseThrow(() -> new RuntimeException("Pull request not found"));
            User reviewer = userRepository.findById(reviewerId)
                    .orElseThrow(() -> new RuntimeException("User not found"));
            
            if (reviewer.getUsername().equals(pr.getAuthorUsername())) {
                throw new IllegalArgumentException("Cannot assign author as reviewer");
            }
            
            ReviewerAssignment assignment = createReviewerAssignment(
                pr, 
                reviewer, 
                ReviewerAssignment.AssignmentType.MANUAL,
                1.0
            );
            assignment.setAssignmentReason(reason);
            
            ReviewerAssignment saved = reviewerAssignmentRepository.save(assignment);
            
            reviewer.setCurrentReviewWorkload(reviewer.getCurrentReviewWorkload() + 1);
            userRepository.save(reviewer);
            
            log.info("Manually assigned reviewer {} to PR #{}", reviewer.getUsername(), pr.getPrNumber());
            return saved;
        });
    }

    public Mono<Void> completeReview(Long assignmentId, ReviewerAssignment.ReviewStatus status) {
        return Mono.fromRunnable(() -> {
            ReviewerAssignment assignment = reviewerAssignmentRepository.findById(assignmentId)
                    .orElseThrow(() -> new RuntimeException("Assignment not found"));
            
            assignment.setReviewStatus(status);
            assignment.setCompletedAt(java.time.LocalDateTime.now());
            reviewerAssignmentRepository.save(assignment);
            
            User reviewer = assignment.getReviewer();
            reviewer.setCurrentReviewWorkload(Math.max(0, reviewer.getCurrentReviewWorkload() - 1));
            reviewer.setTotalReviewsCompleted(reviewer.getTotalReviewsCompleted() + 1);
            
            updateAverageReviewTime(reviewer);
            userRepository.save(reviewer);
            
            log.info("Completed review assignment {} with status {}", assignmentId, status);
        });
    }

    public Flux<ReviewerAssignment> getReviewerWorkload(Long reviewerId) {
        return Mono.fromCallable(() -> userRepository.findById(reviewerId)
                .orElseThrow(() -> new RuntimeException("User not found")))
            .flatMapMany(user -> Flux.fromIterable(
                reviewerAssignmentRepository.findActiveAssignmentsByReviewer(user)
            ));
    }

    private ReviewerAssignment createReviewerAssignment(PullRequest pullRequest, User reviewer, 
                                                       ReviewerAssignment.AssignmentType type, 
                                                       Double confidence) {
        return ReviewerAssignment.builder()
                .pullRequest(pullRequest)
                .reviewer(reviewer)
                .assignmentType(type)
                .reviewStatus(ReviewerAssignment.ReviewStatus.PENDING)
                .confidenceScore(confidence)
                .build();
    }

    private double calculateExpertiseConfidence(User user, Set<String> technologies) {
        Set<String> userExpertise = user.getExpertiseAreas();
        long matchingTechnologies = technologies.stream()
                .filter(userExpertise::contains)
                .count();
        
        double baseConfidence = (double) matchingTechnologies / technologies.size();
        
        double experienceBonus = Math.min(0.3, user.getTotalReviewsCompleted() * 0.01);
        
        return Math.min(1.0, baseConfidence + experienceBonus);
    }

    private void updateAverageReviewTime(User reviewer) {
        Double averageTime = reviewerAssignmentRepository.getAverageReviewTimeHours(reviewer);
        if (averageTime != null) {
            reviewer.setAverageReviewTimeHours(averageTime);
        }
    }
}