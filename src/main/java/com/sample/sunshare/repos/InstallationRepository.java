package com.sample.sunshare.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import com.sample.sunshare.models.Installation;

import java.util.List;

public interface InstallationRepository extends JpaRepository<Installation, Long> {
	List<Installation> findByMembersId(Long userId);
	List<Installation> findByProsumer_Id(Long userId);
	List<Installation> findByIsSharedTrue();
}