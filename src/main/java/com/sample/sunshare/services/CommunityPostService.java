package com.sample.sunshare.services;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import com.sample.sunshare.models.CommunityPost;
import com.sample.sunshare.models.User;
import com.sample.sunshare.repos.CommunityPostRepository;
import com.sample.sunshare.repos.UserRepository;

@Service
public class CommunityPostService {

    private final CommunityPostRepository communityPostRepository;
    private final UserRepository userRepository;

    public CommunityPostService(
            CommunityPostRepository communityPostRepository,
            UserRepository userRepository) {
        this.communityPostRepository = communityPostRepository;
        this.userRepository = userRepository;
    }

    public CommunityPost saveCommunityPost(CommunityPost post, Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        post.setUser(user);
        post.setCreatedAt(LocalDateTime.now());

        return communityPostRepository.save(post);
    }

    public List<CommunityPost> getAllCommunityPosts() {
        return communityPostRepository.findAllByOrderByCreatedAtDesc();
    }

    public CommunityPost getCommunityPostById(Long id) {
        return communityPostRepository.findById(id).orElse(null);
    }

    public CommunityPost updateCommunityPost(
            Long id, CommunityPost updatedPost, Long userId) {

        CommunityPost existingPost = communityPostRepository.findById(id).orElse(null);

        if (existingPost == null || !existingPost.getUser().getId().equals(userId)) {
            return null;
        }

        existingPost.setTitle(updatedPost.getTitle());
        existingPost.setContent(updatedPost.getContent());

        return communityPostRepository.save(existingPost);
    }

    public boolean deleteCommunityPost(Long id, Long userId) {

        CommunityPost post = communityPostRepository.findById(id).orElse(null);
        if (post == null || !post.getUser().getId().equals(userId)) {
            return false;
        }

        communityPostRepository.delete(post);
        return true;
    }
}