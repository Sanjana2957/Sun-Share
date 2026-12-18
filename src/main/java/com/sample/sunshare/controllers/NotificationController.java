package com.sample.sunshare.controllers;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import com.sample.sunshare.models.Notification;
import com.sample.sunshare.services.NotificationService;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @PostMapping
    @PreAuthorize("hasRole('COORDINATOR')")
    public ResponseEntity<Notification> saveNotification(@RequestBody Notification notification) {
        Notification savedNotification = notificationService.saveNotification(notification);
        return new ResponseEntity<>(savedNotification, HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<List<Notification>> getAllNotifications(
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(notificationService.getNotificationsByUser(
                jwt.getClaim("userId")));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Notification> getNotificationById(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        Notification notification = notificationService.getNotificationById(id);

        if (notification == null) {
            return ResponseEntity.notFound().build();
        }
        if (!notification.getUser().getId().equals(jwt.getClaim("userId"))) {
            return ResponseEntity.status(403).build();
        }

        return ResponseEntity.ok(notification);
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<Notification>> getNotificationsByUser(
            @PathVariable Long userId,
            @AuthenticationPrincipal Jwt jwt) {

        if (!userId.equals(jwt.getClaim("userId"))) {
            return ResponseEntity.status(403).build();
        }
        return ResponseEntity.ok(
                notificationService.getNotificationsByUser(userId));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Notification> updateNotification(
            @PathVariable Long id,
            @RequestBody Notification notification,
            @AuthenticationPrincipal Jwt jwt) {

        Notification existing = notificationService.getNotificationById(id);
        if (existing == null) {
            return ResponseEntity.notFound().build();
        }
        if (!existing.getUser().getId().equals(jwt.getClaim("userId"))) {
            return ResponseEntity.status(403).build();
        }
        Notification updatedNotification =
                notificationService.updateNotification(id, notification);

        if (updatedNotification == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(updatedNotification);
    }
    
    @PutMapping("/{id}/read")
    public ResponseEntity<Notification> markAsRead(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {

        Notification existing = notificationService.getNotificationById(id);
        if (existing == null) {
            return ResponseEntity.notFound().build();
        }
        if (!existing.getUser().getId().equals(jwt.getClaim("userId"))) {
            return ResponseEntity.status(403).build();
        }
        Notification notification = notificationService.markAsRead(id);

        if (notification == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(notification);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteNotification(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        Notification existing = notificationService.getNotificationById(id);
        if (existing == null) {
            return ResponseEntity.notFound().build();
        }
        if (!existing.getUser().getId().equals(jwt.getClaim("userId"))) {
            return ResponseEntity.status(403).build();
        }
        boolean deleted = notificationService.deleteNotification(id);

        if (!deleted) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok("Notification deleted successfully");
    }
}