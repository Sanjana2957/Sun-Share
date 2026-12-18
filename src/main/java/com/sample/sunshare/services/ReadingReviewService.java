
package com.sample.sunshare.services;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sample.sunshare.models.EnergyReading;
import com.sample.sunshare.models.ReadingReview;
import com.sample.sunshare.models.User;
import com.sample.sunshare.repos.EnergyReadingRepository;
import com.sample.sunshare.repos.ReadingReviewRepository;
import com.sample.sunshare.repos.UserRepository;

@Service
public class ReadingReviewService {

    private final ReadingReviewRepository readingReviewRepository;
    private final EnergyReadingRepository energyReadingRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public ReadingReviewService(
            ReadingReviewRepository readingReviewRepository,
            EnergyReadingRepository energyReadingRepository,
            UserRepository userRepository,
            NotificationService notificationService) {

        this.readingReviewRepository = readingReviewRepository;
        this.energyReadingRepository = energyReadingRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public ReadingReview saveReadingReview(ReadingReview review, Long coordinatorId) {

        User coordinator = userRepository.findById(coordinatorId)
                .orElseThrow(() -> new RuntimeException("Coordinator not found"));

        if (!"COORDINATOR".equalsIgnoreCase(coordinator.getRole())) {
            throw new RuntimeException("Only coordinators can review readings");
        }

        if (review.getEnergyReading() == null ||
            review.getEnergyReading().getId() == null) {
            throw new RuntimeException("Energy reading is required");
        }

        EnergyReading reading = energyReadingRepository
                .findById(review.getEnergyReading().getId())
                .orElseThrow(() -> new RuntimeException("Energy reading not found"));

        if (!"PENDING".equalsIgnoreCase(reading.getStatus())) {
            throw new RuntimeException("This reading has already been reviewed");
        }

        if (!"APPROVED".equalsIgnoreCase(review.getDecision()) &&
            !"REJECTED".equalsIgnoreCase(review.getDecision())) {
            throw new RuntimeException("Decision must be APPROVED or REJECTED");
        }

        review.setDecision(review.getDecision().toUpperCase());
        review.setReviewedAt(LocalDateTime.now());
        review.setCoordinator(coordinator);
        review.setEnergyReading(reading);

        reading.setStatus(review.getDecision());
        energyReadingRepository.save(reading);

        ReadingReview savedReview = readingReviewRepository.save(review);

        User recipient = reading.getSubmittedBy();

        if (recipient == null) {
            recipient = reading.getInstallation().getProsumer();
        }

        String title = "Energy Reading " + review.getDecision();

        String message = "Your energy reading dated " +
                reading.getReadingDate() + " has been " +
                review.getDecision().toLowerCase() +
                ". Remarks: " + review.getRemarks();

        notificationService.sendNotification(recipient, title, message);

        return savedReview;
    }

    public List<ReadingReview> getAllReadingReviews() {
        return readingReviewRepository.findAll();
    }

    public ReadingReview getReadingReviewById(Long id) {
        return readingReviewRepository.findById(id).orElse(null);
    }

    public ReadingReview updateReadingReview(Long id, ReadingReview updatedReview) {
        ReadingReview existingReview =
                readingReviewRepository.findById(id).orElse(null);

        if (existingReview == null) {
            return null;
        }

        existingReview.setRemarks(updatedReview.getRemarks());

        return readingReviewRepository.save(existingReview);
    }

    public boolean deleteReadingReview(Long id) {
        if (!readingReviewRepository.existsById(id)) {
            return false;
        }

        readingReviewRepository.deleteById(id);
        return true;
    }
}
