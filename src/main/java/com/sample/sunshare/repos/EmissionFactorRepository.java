package com.sample.sunshare.repos;

import java.time.LocalDate;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sample.sunshare.models.EmissionFactor;

public interface EmissionFactorRepository extends JpaRepository<EmissionFactor, Long> {

    Optional<EmissionFactor> findFirstByRegionAndEffectiveDateLessThanEqualOrderByEffectiveDateDesc(
            String region, LocalDate date);

}