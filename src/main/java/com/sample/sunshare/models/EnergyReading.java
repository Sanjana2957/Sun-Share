
package com.sample.sunshare.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import java.time.LocalDate;

@Entity
@Table(name = "energy_readings")
@Getter
@Setter
@NoArgsConstructor
public class EnergyReading {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private LocalDate readingDate;
    private Double energyGenerated;
    private Double energyConsumed;
    private String status;

    @ManyToOne
    @JoinColumn(name = "installation_id", nullable = false)
    private Installation installation;

    @ManyToOne
    @JoinColumn(name = "submitted_by_user_id")
    private User submittedBy;
}
