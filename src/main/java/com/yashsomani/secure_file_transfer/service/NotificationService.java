package com.yashsomani.secure_file_transfer.service;

import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.dto.NotificationResponse;
import com.yashsomani.secure_file_transfer.entity.AppNotification;
import com.yashsomani.secure_file_transfer.repository.NotificationRepository;
import com.yashsomani.secure_file_transfer.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class NotificationService {

    private static final long SSE_TIMEOUT_MS = 30 * 60 * 1000L;

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final Map<String, CopyOnWriteArrayList<SseEmitter>> emittersByEmail = new ConcurrentHashMap<>();

    public NotificationService(
            NotificationRepository notificationRepository,
            UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    public SseEmitter subscribe(String email) {
        String key = normalizeEmail(email);
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);

        CopyOnWriteArrayList<SseEmitter> userEmitters =
                emittersByEmail.computeIfAbsent(key, ignored -> new CopyOnWriteArrayList<>());
        userEmitters.add(emitter);

        Runnable cleanup = () -> removeEmitter(key, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(ex -> cleanup.run());

        try {
            emitter.send(SseEmitter.event().name("connected").data("connected"));
        } catch (IOException e) {
            removeEmitter(key, emitter);
            emitter.complete();
        }

        return emitter;
    }

    // Create notification and push over real-time SSE stream
    public void createNotification(
            String recipientEmail,
            String type,
            String message) {

        User recipient = userRepository.findByEmail(recipientEmail)
                .orElseThrow(() ->
                        new RuntimeException("Recipient not found"));

        AppNotification notification =
                new AppNotification(recipient, type, message);

        AppNotification saved = notificationRepository.save(notification);

        NotificationResponse payload = new NotificationResponse(
                saved.getId(),
                saved.getType(),
                saved.getMessage(),
                saved.isRead(),
                saved.getCreatedAt()
        );

        String targetKey = normalizeEmail(recipient.getEmail());

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatchToEmitters(targetKey, payload);
                }
            });
        } else {
            dispatchToEmitters(targetKey, payload);
        }
    }

    // Get all notifications
    @Transactional(readOnly = true)
    public List<AppNotification> getNotifications(String email) {

        User user = getUser(email);

        return notificationRepository
                .findByRecipientOrderByCreatedAtDesc(user);
    }

    // Get unread notification count
    public long getUnreadCount(String email) {

        User user = getUser(email);

        return notificationRepository
                .countByRecipientAndIsReadFalse(user);
    }

    // Mark a notification as read
    @Transactional
    public void markAsRead(Long notificationId, String email) {

        User user = getUser(email);

        AppNotification notification =
                notificationRepository.findById(notificationId)
                        .orElseThrow(() ->
                                new RuntimeException("Notification not found"));

        if (!notification.getRecipient().getId().equals(user.getId())) {
            throw new RuntimeException("Unauthorized notification access");
        }

        notification.setRead(true);
    }

    // Mark all notifications as read
    @Transactional
    public void markAllAsRead(String email) {

        User user = getUser(email);

        List<AppNotification> notifications =
                notificationRepository
                        .findByRecipientAndIsReadFalseOrderByCreatedAtDesc(user);

        notifications.forEach(notification -> notification.setRead(true));
    }

    private void dispatchToEmitters(String key, NotificationResponse payload) {
        CopyOnWriteArrayList<SseEmitter> emitters = emittersByEmail.get(key);
        if (emitters == null || emitters.isEmpty()) {
            return;
        }

        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event()
                        .name("notification")
                        .data(payload));
            } catch (IOException | IllegalStateException e) {
                removeEmitter(key, emitter);
            }
        }
    }

    private void removeEmitter(String key, SseEmitter emitter) {
        CopyOnWriteArrayList<SseEmitter> emitters = emittersByEmail.get(key);
        if (emitters != null) {
            emitters.remove(emitter);
            if (emitters.isEmpty()) {
                emittersByEmail.remove(key, emitters);
            }
        }
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private User getUser(String email) {

        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));
    }
}
