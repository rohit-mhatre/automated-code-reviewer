package com.codeanalysis.codereview.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.HashSet;

@Entity
@Table(name = "users")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "full_name")
    private String fullName;

    @Column(name = "github_id")
    private String githubId;

    @Column(name = "avatar_url")
    private String avatarUrl;

    @ElementCollection(fetch = FetchType.EAGER)
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private Set<Role> roles = new HashSet<>();

    @ElementCollection
    @CollectionTable(name = "user_expertise", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "technology")
    @Builder.Default
    private Set<String> expertiseAreas = new HashSet<>();

    @Column(name = "review_workload")
    @Builder.Default
    private Integer currentReviewWorkload = 0;

    @Column(name = "average_review_time_hours")
    private Double averageReviewTimeHours;

    @Column(name = "total_reviews_completed")
    @Builder.Default
    private Integer totalReviewsCompleted = 0;

    @Column(name = "is_active")
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;

    @OneToMany(mappedBy = "reviewer", cascade = CascadeType.ALL)
    @Builder.Default
    private List<ReviewerAssignment> reviewerAssignments = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        if (roles.isEmpty()) {
            roles.add(Role.DEVELOPER);
        }
    }

    public enum Role {
        ADMIN, TEAM_LEAD, SENIOR_DEVELOPER, DEVELOPER, REVIEWER
    }
}