package com.codeanalysis.codereview.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class WebhookPayload {
    private String action;
    private PullRequestDto pullRequest;
    private RepositoryDto repository;
    
    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class PullRequestDto {
        private Integer number;
        private String title;
        private String body;
        private String state;
        private boolean draft;
        private UserDto user;
        private BranchDto head;
        private BranchDto base;
        private String createdAt;
        private String updatedAt;
        private String mergedAt;
        private String closedAt;
        private boolean merged;
    }
    
    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class RepositoryDto {
        private String name;
        private String fullName;
        private String cloneUrl;
        private String defaultBranch;
    }
    
    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class UserDto {
        private String login;
        private String email;
        private String name;
        private String avatarUrl;
    }
    
    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class BranchDto {
        private String ref;
        private String sha;
    }
}