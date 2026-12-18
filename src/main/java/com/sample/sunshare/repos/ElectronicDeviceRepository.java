
package com.sample.sunshare.repos;

import java.util.List;
import java.util.Collection;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sample.sunshare.models.ElectronicDevice;

public interface ElectronicDeviceRepository
        extends JpaRepository<ElectronicDevice, Long> {

    List<ElectronicDevice> findByUserId(Long userId);

    List<ElectronicDevice> findByUserIdIn(Collection<Long> userIds);
}
