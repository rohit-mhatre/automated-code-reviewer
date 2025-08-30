package com.codeanalysis.codereview.repository;

import com.codeanalysis.codereview.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Component
public interface UserRepository extends JpaRepository<User, Long> {
    
    Optional<User> findByUsername(String username);
    
    Optional<User> findByEmail(String email);
    
    Optional<User> findByGithubId(String githubId);
    
    List<User> findByIsActiveTrue();
    
    List<User> findByRolesContaining(User.Role role);
    
    @Query("SELECT u FROM User u WHERE u.isActive = true AND :expertise MEMBER OF u.expertiseAreas")
    List<User> findByExpertiseArea(@Param("expertise") String expertise);
    
    @Query("SELECT u FROM User u WHERE u.isActive = true AND u.currentReviewWorkload < :maxWorkload ORDER BY u.currentReviewWorkload ASC, u.averageReviewTimeHours ASC")
    List<User> findAvailableReviewers(@Param("maxWorkload") Integer maxWorkload);
    
    @Query("SELECT DISTINCT u FROM User u JOIN u.expertiseAreas e WHERE u.isActive = true AND e IN :technologies ORDER BY u.currentReviewWorkload ASC, u.totalReviewsCompleted DESC")
    List<User> findReviewersByExpertise(@Param("technologies") Set<String> technologies);
    
    @Query("SELECT AVG(u.currentReviewWorkload) FROM User u WHERE u.isActive = true")
    Double getAverageWorkload();
    
    @Query("SELECT u FROM User u WHERE u.username LIKE %:searchTerm% OR u.fullName LIKE %:searchTerm% OR u.email LIKE %:searchTerm%")
    List<User> searchUsers(@Param("searchTerm") String searchTerm);
}