package com.sample.sunshare.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Table(name = "reading_reviews")
@Getter
@Setter
@NoArgsConstructor
public class ReadingReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String decision;

    private String remarks;

    private LocalDateTime reviewedAt;

    @ManyToOne
    @JoinColumn(name = "reading_id", nullable = false)
    private EnergyReading energyReading;

    @ManyToOne
    @JoinColumn(name = "coordinator_id", nullable = false)
    private User coordinator;
}