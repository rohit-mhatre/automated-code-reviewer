package com.codeanalysis.codereview.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.diff.DiffEntry;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class GitService {
    
    @Value("${app.git.temp-dir}")
    private String tempDir;

    public Mono<String> cloneRepository(String gitUrl, String repositoryName) {
        return Mono.fromCallable(() -> {
            try {
                Path repoPath = Paths.get(tempDir, repositoryName);
                
                if (Files.exists(repoPath)) {
                    log.info("Repository already exists, pulling latest changes: {}", repoPath);
                    try (Git git = Git.open(repoPath.toFile())) {
                        git.pull().call();
                    }
                } else {
                    log.info("Cloning repository {} to {}", gitUrl, repoPath);
                    Git.cloneRepository()
                        .setURI(gitUrl)
                        .setDirectory(repoPath.toFile())
                        .call()
                        .close();
                }
                
                return repoPath.toString();
            } catch (GitAPIException | IOException e) {
                log.error("Failed to clone repository: {}", gitUrl, e);
                throw new RuntimeException("Failed to clone repository: " + e.getMessage(), e);
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    public Mono<List<String>> getChangedFiles(String repoPath, String sourceBranch, String targetBranch) {
        return Mono.fromCallable(() -> {
            try (Repository repo = new FileRepositoryBuilder()
                    .setGitDir(new File(repoPath, ".git"))
                    .build();
                 Git git = new Git(repo)) {
                
                ObjectId sourceId = repo.resolve(sourceBranch);
                ObjectId targetId = repo.resolve(targetBranch);
                
                if (sourceId == null || targetId == null) {
                    throw new IllegalArgumentException("Invalid branch references");
                }
                
                List<DiffEntry> diffs = git.diff()
                        .setOldTree(prepareTreeParser(repo, targetId))
                        .setNewTree(prepareTreeParser(repo, sourceId))
                        .call();
                
                return diffs.stream()
                        .map(diff -> diff.getNewPath())
                        .filter(path -> !path.equals("/dev/null"))
                        .collect(Collectors.toList());
                        
            } catch (IOException | GitAPIException e) {
                log.error("Failed to get changed files for repo: {}", repoPath, e);
                throw new RuntimeException("Failed to get changed files: " + e.getMessage(), e);
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    public Mono<String> getLatestCommitHash(String repoPath, String branch) {
        return Mono.fromCallable(() -> {
            try (Repository repo = new FileRepositoryBuilder()
                    .setGitDir(new File(repoPath, ".git"))
                    .build()) {
                
                ObjectId branchId = repo.resolve(branch);
                if (branchId == null) {
                    throw new IllegalArgumentException("Branch not found: " + branch);
                }
                
                return branchId.getName();
                
            } catch (IOException e) {
                log.error("Failed to get latest commit hash for repo: {}", repoPath, e);
                throw new RuntimeException("Failed to get commit hash: " + e.getMessage(), e);
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    public Mono<List<String>> detectTechnologies(String repoPath) {
        return Mono.fromCallable(() -> {
            try {
                Path path = Paths.get(repoPath);
                List<String> technologies = Files.walk(path)
                        .filter(Files::isRegularFile)
                        .map(file -> file.getFileName().toString())
                        .map(this::mapFileToTechnology)
                        .filter(tech -> tech != null)
                        .distinct()
                        .collect(Collectors.toList());
                
                return technologies;
            } catch (IOException e) {
                log.error("Failed to detect technologies for repo: {}", repoPath, e);
                throw new RuntimeException("Failed to detect technologies: " + e.getMessage(), e);
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    public Mono<Integer> countLinesOfCode(String repoPath, List<String> changedFiles) {
        return Mono.fromCallable(() -> {
            try {
                int totalLines = 0;
                for (String file : changedFiles) {
                    Path filePath = Paths.get(repoPath, file);
                    if (Files.exists(filePath) && isCodeFile(file)) {
                        totalLines += Files.readAllLines(filePath).size();
                    }
                }
                return totalLines;
            } catch (IOException e) {
                log.error("Failed to count lines of code for repo: {}", repoPath, e);
                throw new RuntimeException("Failed to count lines of code: " + e.getMessage(), e);
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    private org.eclipse.jgit.treewalk.AbstractTreeIterator prepareTreeParser(Repository repository, ObjectId objectId) throws IOException {
        try (RevWalk walk = new RevWalk(repository)) {
            RevCommit commit = walk.parseCommit(objectId);
            org.eclipse.jgit.treewalk.CanonicalTreeParser treeParser = new org.eclipse.jgit.treewalk.CanonicalTreeParser();
            try (org.eclipse.jgit.lib.ObjectReader reader = repository.newObjectReader()) {
                treeParser.reset(reader, commit.getTree());
            }
            walk.dispose();
            return treeParser;
        }
    }

    private String mapFileToTechnology(String fileName) {
        if (fileName.endsWith(".java")) return "Java";
        if (fileName.endsWith(".js") || fileName.endsWith(".jsx")) return "JavaScript";
        if (fileName.endsWith(".ts") || fileName.endsWith(".tsx")) return "TypeScript";
        if (fileName.endsWith(".py")) return "Python";
        if (fileName.endsWith(".go")) return "Go";
        if (fileName.endsWith(".rs")) return "Rust";
        if (fileName.endsWith(".cpp") || fileName.endsWith(".c")) return "C++";
        if (fileName.endsWith(".cs")) return "C#";
        if (fileName.endsWith(".php")) return "PHP";
        if (fileName.endsWith(".rb")) return "Ruby";
        if (fileName.endsWith(".kt")) return "Kotlin";
        if (fileName.endsWith(".swift")) return "Swift";
        if (fileName.equals("Dockerfile")) return "Docker";
        if (fileName.equals("pom.xml") || fileName.equals("build.gradle")) return "Build Tools";
        return null;
    }

    private boolean isCodeFile(String fileName) {
        return fileName.matches(".*\\.(java|js|jsx|ts|tsx|py|go|rs|cpp|c|cs|php|rb|kt|swift)$");
    }
}