package com.codeanalysis.codereview.controller;

import com.codeanalysis.codereview.entity.PullRequest;
import com.codeanalysis.codereview.entity.Repository;
import com.codeanalysis.codereview.repository.PullRequestRepository;
import com.codeanalysis.codereview.service.CodeAnalysisService;
import com.codeanalysis.codereview.service.ReviewerAssignmentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@WebFluxTest(PullRequestController.class)
class PullRequestControllerTest {
    
    @Autowired
    private WebTestClient webTestClient;
    
    @MockBean
    private PullRequestRepository pullRequestRepository;
    
    @MockBean
    private CodeAnalysisService codeAnalysisService;
    
    @MockBean
    private ReviewerAssignmentService reviewerAssignmentService;
    
    @Test
    void testGetPullRequest() {
        Repository repository = Repository.builder()
                .id(1L)
                .name("test-repo")
                .build();
        
        PullRequest pullRequest = PullRequest.builder()
                .id(1L)
                .prNumber(123)
                .title("Test PR")
                .repository(repository)
                .build();
        
        when(pullRequestRepository.findByIdWithAnalysisResults(1L))
                .thenReturn(Optional.of(pullRequest));
        
        webTestClient.get()
                .uri("/api/pull-requests/1")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(1)
                .jsonPath("$.prNumber").isEqualTo(123)
                .jsonPath("$.title").isEqualTo("Test PR");
    }
    
    @Test
    void testTriggerAnalysis() {
        Repository repository = Repository.builder()
                .id(1L)
                .name("test-repo")
                .build();
        
        PullRequest pullRequest = PullRequest.builder()
                .id(1L)
                .prNumber(123)
                .repository(repository)
                .build();
        
        when(pullRequestRepository.findById(1L)).thenReturn(Optional.of(pullRequest));
        when(codeAnalysisService.analyzePullRequest(any())).thenReturn(Mono.just(any()));
        
        webTestClient.post()
                .uri("/api/pull-requests/1/analyze")
                .exchange()
                .expectStatus().isOk();
    }
}