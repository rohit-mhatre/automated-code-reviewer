package com.codeanalysis.codereview.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import reactor.test.StepVerifier;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@ExtendWith(MockitoExtension.class)
class GitServiceTest {
    
    @InjectMocks
    private GitService gitService;
    
    @BeforeEach
    void setUp() throws Exception {
        Path tempDir = Files.createTempDirectory("git-test");
        ReflectionTestUtils.setField(gitService, "tempDir", tempDir.toString());
    }
    
    @Test
    void testDetectTechnologies() {
        String repoPath = getClass().getClassLoader().getResource("test-repo").getPath();
        
        StepVerifier.create(gitService.detectTechnologies(repoPath))
                .expectNextMatches(technologies -> technologies.contains("Java"))
                .verifyComplete();
    }
    
    @Test
    void testCountLinesOfCode() {
        List<String> changedFiles = List.of("src/main/java/Test.java", "src/main/resources/application.yml");
        String repoPath = getClass().getClassLoader().getResource("test-repo").getPath();
        
        StepVerifier.create(gitService.countLinesOfCode(repoPath, changedFiles))
                .expectNextMatches(lines -> lines > 0)
                .verifyComplete();
    }
}