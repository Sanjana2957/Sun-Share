package com.sample.sunshare.repos;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import com.sample.sunshare.models.Notification;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByUserId(Long userId);

}