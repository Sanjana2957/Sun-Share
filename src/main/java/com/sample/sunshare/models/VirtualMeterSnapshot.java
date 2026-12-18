package com.sample.sunshare.models;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "virtual_meter_snapshots",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_virtual_meter_installation_recorded",
                columnNames = {"installation_id", "recorded_at"}),
        indexes = {
                @Index(name = "idx_virtual_meter_installation_time", columnList = "installation_id, recorded_at"),
                @Index(name = "idx_virtual_meter_local_date", columnList = "local_date")
        })
@Getter
@Setter
@NoArgsConstructor
public class VirtualMeterSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "installation_id", nullable = false)
    private Installation installation;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    @Column(name = "local_date", nullable = false)
    private LocalDate localDate;

    @Column(nullable = false, length = 20)
    private String source;

    @Column(nullable = false, length = 40)
    private String dataSource;

    @Column(name = "solar_power_kw", nullable = false)
    private double solarPowerKw;

    @Column(name = "consumption_power_kw", nullable = false)
    private double consumptionPowerKw;

    @Column(name = "surplus_deficit_kw", nullable = false)
    private double surplusDeficitKw;

    @Column(name = "generated_today_kwh", nullable = false)
    private double generatedTodayKwh;

    @Column(name = "consumed_today_kwh", nullable = false)
    private double consumedTodayKwh;

    @Column(name = "generated_month_kwh", nullable = false)
    private double generatedMonthKwh;

    @Column(name = "consumed_month_kwh", nullable = false)
    private double consumedMonthKwh;

    @Column(name = "estimated_voltage_v", nullable = false)
    private double estimatedVoltageV;

    @Column(name = "estimated_current_a", nullable = false)
    private double estimatedCurrentA;

    @Column(name = "estimated_power_factor", nullable = false)
    private double estimatedPowerFactor;

    @Column(name = "weather_condition", length = 100)
    private String weatherCondition;

    @Column(name = "temperature_celsius")
    private Double temperatureCelsius;

    @Column(name = "cloud_cover_percent")
    private Double cloudCoverPercent;

    @Column(name = "rainfall_millimeters")
    private Double rainfallMillimeters;

    @Column(name = "shortwave_radiation_wm2")
    private Double shortwaveRadiationWattsPerSquareMeter;
}
