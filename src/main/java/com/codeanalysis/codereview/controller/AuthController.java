package com.codeanalysis.codereview.controller;

import com.codeanalysis.codereview.service.GitHubUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Slf4j
public class AuthController {
    
    private final GitHubUserService gitHubUserService;

    @GetMapping("/success")
    public Mono<Map<String, Object>> authSuccess(@AuthenticationPrincipal OAuth2User oauth2User) {
        log.info("OAuth2 authentication successful for user: {}", oauth2User.getName());
        
        return gitHubUserService.createOrUpdateUser(oauth2User)
                .map(user -> {
                    Map<String, Object> response = new HashMap<>();
                    response.put("success", true);
                    response.put("user", Map.of(
                            "id", user.getId(),
                            "username", user.getUsername(),
                            "email", user.getEmail(),
                            "fullName", user.getFullName(),
                            "avatarUrl", user.getAvatarUrl(),
                            "githubId", user.getGithubId()
                    ));
                    response.put("message", "Authentication successful");
                    return response;
                });
    }

    @GetMapping("/user")
    public Mono<Map<String, Object>> getCurrentUser(@AuthenticationPrincipal OAuth2User oauth2User) {
        if (oauth2User == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("authenticated", false);
            return Mono.just(response);
        }

        return gitHubUserService.findByGithubId(oauth2User.getName())
                .map(user -> {
                    Map<String, Object> response = new HashMap<>();
                    response.put("authenticated", true);
                    response.put("user", Map.of(
                            "id", user.getId(),
                            "username", user.getUsername(),
                            "email", user.getEmail(),
                            "fullName", user.getFullName(),
                            "avatarUrl", user.getAvatarUrl(),
                            "githubId", user.getGithubId()
                    ));
                    return response;
                })
                .switchIfEmpty(Mono.fromCallable(() -> {
                    Map<String, Object> response = new HashMap<>();
                    response.put("authenticated", false);
                    return response;
                }));
    }

    @PostMapping("/logout")
    public Mono<Map<String, String>> logout() {
        // In a real application, you'd invalidate the session/token
        Map<String, String> response = new HashMap<>();
        response.put("message", "Logged out successfully");
        return Mono.just(response);
    }
}