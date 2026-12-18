package com.sample.sunshare.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import com.sample.sunshare.models.ReadingReview;
import java.util.Optional;

public interface ReadingReviewRepository extends JpaRepository<ReadingReview, Long> {
    Optional<ReadingReview> findFirstByEnergyReading_IdOrderByReviewedAtDesc(Long readingId);
}