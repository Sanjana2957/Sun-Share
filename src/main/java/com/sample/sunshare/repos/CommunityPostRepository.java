package com.sample.sunshare.repos;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sample.sunshare.models.CommunityPost;

public interface CommunityPostRepository extends JpaRepository<CommunityPost, Long> {

    List<CommunityPost> findAllByOrderByCreatedAtDesc();

}