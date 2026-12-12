package com.yashsomani.secure_file_transfer.dto;

import java.time.LocalDateTime;

public class FriendRequestResponse {

    private Long id;
    private UserSummaryResponse sender;
    private UserSummaryResponse recipient;
    private String status;
    private LocalDateTime createdAt;

    public FriendRequestResponse(
            Long id,
            UserSummaryResponse sender,
            UserSummaryResponse recipient,
            String status,
            LocalDateTime createdAt) {

        this.id = id;
        this.sender = sender;
        this.recipient = recipient;
        this.status = status;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public UserSummaryResponse getSender() {
        return sender;
    }

    public UserSummaryResponse getRecipient() {
        return recipient;
    }

    public String getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
