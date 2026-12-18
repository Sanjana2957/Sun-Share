
package com.sample.sunshare.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "electronic_devices")
@Getter
@Setter
@NoArgsConstructor
public class ElectronicDevice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String deviceName;
    private Double powerRatingWatts;
    private Integer quantity;
    private Double dailyUsageHours;
    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    private User user;
}
