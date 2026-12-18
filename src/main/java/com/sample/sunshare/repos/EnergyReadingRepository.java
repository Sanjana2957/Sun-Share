
package com.sample.sunshare.repos;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.sample.sunshare.models.EnergyReading;

public interface EnergyReadingRepository extends JpaRepository<EnergyReading, Long> {

    boolean existsByInstallationIdAndReadingDate(
            Long installationId, LocalDate readingDate);

    boolean existsByInstallationIdAndSubmittedBy_IdAndReadingDate(
            Long installationId, Long userId, LocalDate readingDate);

    List<EnergyReading> findBySubmittedBy_Id(Long userId);

    Optional<EnergyReading> findByIdAndSubmittedBy_Id(Long id, Long userId);

    @Query("SELECT COALESCE(SUM(e.energyGenerated), 0) FROM EnergyReading e WHERE e.status = 'APPROVED'")
    Double getTotalApprovedEnergyGenerated();

    @Query("SELECT COALESCE(SUM(e.energyConsumed), 0) FROM EnergyReading e WHERE e.status = 'APPROVED'")
    Double getTotalApprovedEnergyConsumed();

    @Query("SELECT COALESCE(SUM(e.energyGenerated), 0) FROM EnergyReading e WHERE e.installation.id = :installationId AND e.status = 'APPROVED'")
    Double getGeneratedEnergyByInstallation(@Param("installationId") Long installationId);

    @Query("SELECT COALESCE(SUM(e.energyConsumed), 0) FROM EnergyReading e WHERE e.installation.id = :installationId AND e.status = 'APPROVED'")
    Double getConsumedEnergyByInstallation(@Param("installationId") Long installationId);

    @Query("SELECT COALESCE(SUM(e.energyGenerated), 0) FROM EnergyReading e WHERE e.status = 'APPROVED' AND e.readingDate BETWEEN :startDate AND :endDate")
    Double getGeneratedEnergyByDateRange(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Query("SELECT COALESCE(SUM(e.energyConsumed), 0) FROM EnergyReading e WHERE e.status = 'APPROVED' AND e.readingDate BETWEEN :startDate AND :endDate")
    Double getConsumedEnergyByDateRange(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Query("""
            SELECT COALESCE(SUM(e.energyGenerated), 0)
            FROM EnergyReading e
            WHERE e.installation.id = :installationId
              AND e.status = 'APPROVED'
              AND e.readingDate BETWEEN :startDate AND :endDate
            """)
    Double getGeneratedEnergyByInstallationAndDateRange(
            @Param("installationId") Long installationId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Query("""
            SELECT COALESCE(SUM(e.energyConsumed), 0)
            FROM EnergyReading e
            WHERE e.installation.id = :installationId
              AND e.status = 'APPROVED'
              AND e.readingDate BETWEEN :startDate AND :endDate
            """)
    Double getConsumedEnergyByInstallationAndDateRange(
            @Param("installationId") Long installationId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Query("""
            SELECT e.readingDate, COALESCE(SUM(e.energyGenerated), 0),
                   COALESCE(SUM(e.energyConsumed), 0)
            FROM EnergyReading e
            WHERE e.status = 'APPROVED'
              AND e.readingDate BETWEEN :startDate AND :endDate
              AND (:installationId IS NULL OR e.installation.id = :installationId)
            GROUP BY e.readingDate
            ORDER BY e.readingDate
            """)
    List<Object[]> getDailyApprovedEnergy(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("installationId") Long installationId);

    @Query("""
            SELECT i.id, i.installationName, i.location, i.capacity,
                   COALESCE(SUM(e.energyGenerated), 0),
                   COALESCE(SUM(e.energyConsumed), 0)
            FROM Installation i
            LEFT JOIN EnergyReading e
              ON e.installation = i AND e.status = 'APPROVED'
            WHERE i.isShared = true
            GROUP BY i.id, i.installationName, i.location, i.capacity
            ORDER BY COALESCE(SUM(e.energyGenerated), 0) DESC
            """)
    List<Object[]> getInstallationLeaderboard();
}
