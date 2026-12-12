package com.yashsomani.secure_file_transfer.dto;

public class UserSummaryResponse {

    private Long id;
    private String username;
    private String email;

    public UserSummaryResponse(
            Long id, String username, String email) {
        this.id = id;
        this.username = username;
        this.email = email;
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getEmail() {
        return email;
    }
}