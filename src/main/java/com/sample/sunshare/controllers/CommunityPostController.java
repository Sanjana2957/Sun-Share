package com.sample.sunshare.controllers;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import com.sample.sunshare.models.CommunityPost;
import com.sample.sunshare.services.CommunityPostService;

@RestController
@RequestMapping("/api/community-posts")
public class CommunityPostController {

    private final CommunityPostService communityPostService;

    public CommunityPostController(CommunityPostService communityPostService) {
        this.communityPostService = communityPostService;
    }

    @PostMapping
    public ResponseEntity<CommunityPost> saveCommunityPost(
            @RequestBody CommunityPost post,
            @AuthenticationPrincipal Jwt jwt) {
        CommunityPost savedPost = communityPostService.saveCommunityPost(
                post, jwt.getClaim("userId"));
        return new ResponseEntity<>(savedPost, HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<List<CommunityPost>> getAllCommunityPosts() {
        return ResponseEntity.ok(communityPostService.getAllCommunityPosts());
    }

    @GetMapping("/{id}")
    public ResponseEntity<CommunityPost> getCommunityPostById(@PathVariable Long id) {
        CommunityPost post = communityPostService.getCommunityPostById(id);

        if (post == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(post);
    }

    @PutMapping("/{id}")
    public ResponseEntity<CommunityPost> updateCommunityPost(
            @PathVariable Long id,
            @RequestBody CommunityPost post,
            @AuthenticationPrincipal Jwt jwt) {

        CommunityPost updatedPost = communityPostService.updateCommunityPost(
                id, post, jwt.getClaim("userId"));

        if (updatedPost == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(updatedPost);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteCommunityPost(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        boolean deleted = communityPostService.deleteCommunityPost(
                id, jwt.getClaim("userId"));

        if (!deleted) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok("Community post deleted successfully");
    }
}