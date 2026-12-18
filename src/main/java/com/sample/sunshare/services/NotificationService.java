package com.sample.sunshare.services;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import com.sample.sunshare.models.Notification;
import com.sample.sunshare.models.User;
import com.sample.sunshare.repos.NotificationRepository;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    public Notification saveNotification(Notification notification) {
        return notificationRepository.save(notification);
    }

    public Notification sendNotification(User user, String title, String message) {

        Notification notification = new Notification();

        notification.setTitle(title);
        notification.setMessage(message);
        notification.setRead(false);
        notification.setCreatedAt(LocalDateTime.now());
        notification.setUser(user);

        return notificationRepository.save(notification);
    }

    public List<Notification> getAllNotifications() {
        return notificationRepository.findAll();
    }

    public List<Notification> getNotificationsByUser(Long userId) {
        return notificationRepository.findByUserId(userId);
    }

    public Notification getNotificationById(Long id) {
        return notificationRepository.findById(id).orElse(null);
    }

    public Notification updateNotification(Long id, Notification updatedNotification) {
        Notification existingNotification = notificationRepository.findById(id).orElse(null);

        if (existingNotification == null) {
            return null;
        }

        existingNotification.setTitle(updatedNotification.getTitle());
        existingNotification.setMessage(updatedNotification.getMessage());
        existingNotification.setRead(updatedNotification.isRead());

        return notificationRepository.save(existingNotification);
    }

    public boolean deleteNotification(Long id) {
        if (!notificationRepository.existsById(id)) {
            return false;
        }

        notificationRepository.deleteById(id);
        return true;
    }
    
    public Notification markAsRead(Long id) {

        Notification notification = notificationRepository.findById(id).orElse(null);

        if (notification == null) {
            return null;
        }

        notification.setRead(true);

        return notificationRepository.save(notification);
    }
}