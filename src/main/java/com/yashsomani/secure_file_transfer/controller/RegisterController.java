package com.yashsomani.secure_file_transfer.controller;

import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.dto.RegistrationRequest;
import com.yashsomani.secure_file_transfer.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
@Validated
public class RegisterController {

    private final UserService userService;

    public RegisterController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping(value = "/register", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> registerUserJson(@Valid @RequestBody RegistrationRequest request) {
        return createUserResponse(request.getUsername(), request.getEmail(), request.getPassword());
    }

    @PostMapping(value = "/register", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<String> registerUserForm(
            @RequestParam String username,
            @RequestParam String email,
            @RequestParam String password) {
        return createUserResponse(username, email, password);
    }

    private ResponseEntity<String> createUserResponse(String username, String email, String password) {
        try {
            User user = userService.registerUser(username, email, password);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body("Registration successful! User ID: " + user.getId());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
}
