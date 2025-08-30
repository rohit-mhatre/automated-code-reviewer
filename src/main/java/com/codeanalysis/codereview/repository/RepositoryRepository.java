package com.codeanalysis.codereview.repository;

import com.codeanalysis.codereview.entity.Repository;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Component
public interface RepositoryRepository extends JpaRepository<Repository, Long> {
    
    Optional<Repository> findByName(String name);
    
    Optional<Repository> findByGitUrl(String gitUrl);
    
    List<Repository> findByStatus(Repository.RepositoryStatus status);
    
    @Query("SELECT r FROM Repository r WHERE r.lastAnalyzedAt < :threshold OR r.lastAnalyzedAt IS NULL")
    List<Repository> findRepositoriesNeedingAnalysis(@Param("threshold") LocalDateTime threshold);
    
    @Query("SELECT r FROM Repository r LEFT JOIN FETCH r.codeMetrics cm WHERE r.id = :id")
    Optional<Repository> findByIdWithMetrics(@Param("id") Long id);
    
    @Query("SELECT COUNT(r) FROM Repository r WHERE r.status = :status")
    long countByStatus(@Param("status") Repository.RepositoryStatus status);
    
    @Query("SELECT r FROM Repository r WHERE r.name LIKE %:searchTerm% OR r.gitUrl LIKE %:searchTerm%")
    List<Repository> searchRepositories(@Param("searchTerm") String searchTerm);
}