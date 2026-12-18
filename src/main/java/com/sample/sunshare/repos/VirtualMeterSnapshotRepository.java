package com.sample.sunshare.repos;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sample.sunshare.models.VirtualMeterSnapshot;

public interface VirtualMeterSnapshotRepository extends JpaRepository<VirtualMeterSnapshot, Long> {

    Optional<VirtualMeterSnapshot> findTopByInstallation_IdOrderByRecordedAtDesc(Long installationId);

    List<VirtualMeterSnapshot> findByInstallation_IdAndRecordedAtAfterOrderByRecordedAtAsc(
            Long installationId, Instant start);

    List<VirtualMeterSnapshot> findByInstallation_IdAndLocalDateOrderByRecordedAtAsc(
            Long installationId, LocalDate localDate);

    List<VirtualMeterSnapshot> findByInstallation_IdAndLocalDateBetweenOrderByRecordedAtAsc(
            Long installationId, LocalDate start, LocalDate end);

    List<VirtualMeterSnapshot> findByRecordedAtAfterOrderByRecordedAtAsc(Instant start);
}
