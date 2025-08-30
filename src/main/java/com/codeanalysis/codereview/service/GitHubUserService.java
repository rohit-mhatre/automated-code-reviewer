package com.codeanalysis.codereview.service;

import com.codeanalysis.codereview.entity.User;
import com.codeanalysis.codereview.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class GitHubUserService {
    
    private final UserRepository userRepository;

    public Mono<User> createOrUpdateUser(OAuth2User oauth2User) {
        String githubId = oauth2User.getName(); // GitHub ID
        String username = oauth2User.getAttribute("login");
        String email = oauth2User.getAttribute("email");
        String fullName = oauth2User.getAttribute("name");
        String avatarUrl = oauth2User.getAttribute("avatar_url");

        log.info("Creating or updating user with GitHub ID: {}, username: {}", githubId, username);

        return Mono.fromCallable(() -> {
            // Check if user already exists
            User existingUser = userRepository.findByGithubId(githubId).orElse(null);
            
            if (existingUser != null) {
                // Update existing user
                existingUser.setEmail(email != null ? email : existingUser.getEmail());
                existingUser.setFullName(fullName != null ? fullName : existingUser.getFullName());
                existingUser.setAvatarUrl(avatarUrl);
                existingUser.setLastLoginAt(LocalDateTime.now());
                
                log.info("Updating existing user: {}", existingUser.getUsername());
                return userRepository.save(existingUser);
            } else {
                // Create new user
                User newUser = User.builder()
                        .username(username)
                        .email(email != null ? email : username + "@github.local")
                        .fullName(fullName != null ? fullName : username)
                        .githubId(githubId)
                        .avatarUrl(avatarUrl)
                        .lastLoginAt(LocalDateTime.now())
                        .isActive(true)
                        .build();
                
                log.info("Creating new user: {}", newUser.getUsername());
                return userRepository.save(newUser);
            }
        });
    }

    public Mono<User> findByGithubId(String githubId) {
        return Mono.fromCallable(() -> userRepository.findByGithubId(githubId).orElse(null));
    }

    public Mono<User> findByUsername(String username) {
        return Mono.fromCallable(() -> userRepository.findByUsername(username).orElse(null));
    }
}