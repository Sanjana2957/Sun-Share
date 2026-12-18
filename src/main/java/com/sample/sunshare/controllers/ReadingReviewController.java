
package com.sample.sunshare.controllers;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import com.sample.sunshare.dto.ReadingReviewResponse;
import com.sample.sunshare.models.ReadingReview;
import com.sample.sunshare.services.ReadingReviewService;

@RestController
@RequestMapping("/api/reading-reviews")
@PreAuthorize("hasRole('COORDINATOR')")
public class ReadingReviewController {

    private final ReadingReviewService readingReviewService;

    public ReadingReviewController(ReadingReviewService readingReviewService) {
        this.readingReviewService = readingReviewService;
    }

    @PostMapping
    public ResponseEntity<ReadingReviewResponse> saveReadingReview(
            @RequestBody ReadingReview review,
            @AuthenticationPrincipal Jwt jwt) {

        Long coordinatorId = jwt.getClaim("userId");

        ReadingReview savedReview =
                readingReviewService.saveReadingReview(review, coordinatorId);

        return new ResponseEntity<>(ReadingReviewResponse.from(savedReview), HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<List<ReadingReviewResponse>> getAllReadingReviews() {
        return ResponseEntity.ok(readingReviewService.getAllReadingReviews().stream()
                .map(ReadingReviewResponse::from)
                .toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ReadingReviewResponse> getReadingReviewById(
            @PathVariable Long id) {

        ReadingReview review =
                readingReviewService.getReadingReviewById(id);

        if (review == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(ReadingReviewResponse.from(review));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ReadingReviewResponse> updateReadingReview(
            @PathVariable Long id,
            @RequestBody ReadingReview review) {

        ReadingReview updatedReview =
                readingReviewService.updateReadingReview(id, review);

        if (updatedReview == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(ReadingReviewResponse.from(updatedReview));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteReadingReview(
            @PathVariable Long id) {

        boolean deleted = readingReviewService.deleteReadingReview(id);

        if (!deleted) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok("Reading review deleted successfully");
    }
}
