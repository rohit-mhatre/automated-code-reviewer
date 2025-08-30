package com.codeanalysis.codereview.service;

import com.codeanalysis.codereview.entity.PullRequest;
import com.codeanalysis.codereview.entity.Repository;
import com.codeanalysis.codereview.entity.User;
import com.codeanalysis.codereview.repository.PullRequestRepository;
import com.codeanalysis.codereview.repository.ReviewerAssignmentRepository;
import com.codeanalysis.codereview.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReviewerAssignmentServiceTest {
    
    @Mock
    private UserRepository userRepository;
    
    @Mock
    private ReviewerAssignmentRepository reviewerAssignmentRepository;
    
    @Mock
    private PullRequestRepository pullRequestRepository;
    
    @Mock
    private GitService gitService;
    
    @InjectMocks
    private ReviewerAssignmentService reviewerAssignmentService;
    
    private PullRequest testPullRequest;
    private Repository testRepository;
    private List<User> testUsers;
    
    @BeforeEach
    void setUp() {
        testRepository = Repository.builder()
                .id(1L)
                .name("test-repo")
                .gitUrl("https://github.com/test/repo.git")
                .defaultBranch("main")
                .build();
        
        testPullRequest = PullRequest.builder()
                .id(1L)
                .prNumber(123)
                .title("Test PR")
                .sourceBranch("feature/test")
                .targetBranch("main")
                .authorUsername("author")
                .repository(testRepository)
                .build();
        
        testUsers = List.of(
                User.builder()
                        .id(1L)
                        .username("reviewer1")
                        .expertiseAreas(Set.of("Java", "Spring Boot"))
                        .currentReviewWorkload(2)
                        .totalReviewsCompleted(10)
                        .build(),
                User.builder()
                        .id(2L)
                        .username("reviewer2")
                        .expertiseAreas(Set.of("TypeScript", "React"))
                        .currentReviewWorkload(1)
                        .totalReviewsCompleted(15)
                        .build()
        );
    }
    
    @Test
    void testAssignReviewersByExpertise() {
        when(gitService.cloneRepository(any(), any())).thenReturn(Mono.just("/tmp/test"));
        when(gitService.detectTechnologies(any())).thenReturn(Mono.just(List.of("Java", "Spring Boot")));
        when(userRepository.findReviewersByExpertise(anySet())).thenReturn(testUsers);
        when(reviewerAssignmentRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(userRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        
        StepVerifier.create(reviewerAssignmentService.assignReviewers(testPullRequest))
                .expectNextCount(2)
                .verifyComplete();
    }
}