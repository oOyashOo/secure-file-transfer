package com.yashsomani.secure_file_transfer.controller;

import com.yashsomani.secure_file_transfer.dto.FriendRequestResponse;
import com.yashsomani.secure_file_transfer.dto.PageResponse;
import com.yashsomani.secure_file_transfer.dto.UserSummaryResponse;
import com.yashsomani.secure_file_transfer.entity.FriendRequest;
import com.yashsomani.secure_file_transfer.service.FriendService;
import com.yashsomani.secure_file_transfer.service.UserService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/friends")
public class FriendController {

    private final FriendService friendService;
    private final UserService userService;

    public FriendController(
            FriendService friendService,
            UserService userService) {
        this.friendService = friendService;
        this.userService = userService;
    }

    @PostMapping("/requests")
    public ResponseEntity<FriendRequestResponse> sendRequest(
            @RequestParam String recipientEmail,
            Authentication authentication) {

        FriendRequest request = friendService.sendRequest(
                authentication.getName(), recipientEmail);

        return ResponseEntity.ok(toResponse(request));
    }

    @GetMapping("/requests/received")
    public ResponseEntity<List<FriendRequestResponse>> getReceivedRequests(
            Authentication authentication) {

        return ResponseEntity.ok(
                friendService.getReceivedRequests(authentication.getName())
                        .stream()
                        .map(FriendController::toResponse)
                        .toList());
    }

    @GetMapping("/requests/sent")
    public ResponseEntity<List<FriendRequestResponse>> getSentRequests(
            Authentication authentication) {

        return ResponseEntity.ok(
                friendService.getSentRequests(authentication.getName())
                        .stream()
                        .map(FriendController::toResponse)
                        .toList());
    }

    @PostMapping("/requests/{id}/accept")
    public ResponseEntity<Void> acceptRequest(
            @PathVariable Long id,
            Authentication authentication) {

        friendService.acceptRequest(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/requests/{id}/reject")
    public ResponseEntity<Void> rejectRequest(
            @PathVariable Long id,
            Authentication authentication) {

        friendService.rejectRequest(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/requests/{id}")
    public ResponseEntity<Void> cancelRequest(
            @PathVariable Long id,
            Authentication authentication) {

        friendService.cancelRequest(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    public ResponseEntity<List<UserSummaryResponse>> getFriends(
            Authentication authentication) {

        List<UserSummaryResponse> friends = friendService.getFriends(authentication.getName())
                .stream()
                .map(user -> new UserSummaryResponse(
                        user.getId(),
                        user.getUsername(),
                        user.getEmail()))
                .toList();

        return ResponseEntity.ok(friends);
    }

    @GetMapping("/paged")
    public ResponseEntity<PageResponse<UserSummaryResponse>> getFriendsPaged(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {

        List<UserSummaryResponse> all = friendService.getFriends(authentication.getName())
                .stream()
                .map(user -> new UserSummaryResponse(
                        user.getId(),
                        user.getUsername(),
                        user.getEmail()))
                .toList();

        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        int fromIndex = Math.min(safePage * safeSize, all.size());
        int toIndex = Math.min(fromIndex + safeSize, all.size());
        int totalPages = all.isEmpty() ? 0 : (int) Math.ceil((double) all.size() / safeSize);

        return ResponseEntity.ok(new PageResponse<>(
                all.subList(fromIndex, toIndex),
                safePage,
                safeSize,
                all.size(),
                totalPages,
                toIndex < all.size(),
                safePage > 0
        ));
    }

    @DeleteMapping("/{friendId}")
    public ResponseEntity<Void> removeFriend(
            @PathVariable Long friendId,
            Authentication authentication) {

        friendService.removeFriend(friendId, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    private static FriendRequestResponse toResponse(
            FriendRequest request) {

        UserSummaryResponse sender = new UserSummaryResponse(
                request.getSender().getId(),
                request.getSender().getUsername(),
                request.getSender().getEmail());

        UserSummaryResponse recipient = new UserSummaryResponse(
                request.getRecipient().getId(),
                request.getRecipient().getUsername(),
                request.getRecipient().getEmail());

        return new FriendRequestResponse(
                request.getId(),
                sender,
                recipient,
                request.getStatus().name(),
                request.getCreatedAt());
    }

    @GetMapping("/search")
    public ResponseEntity<List<UserSummaryResponse>> searchUsers(
            @RequestParam String query,
            Authentication authentication) {

        List<UserSummaryResponse> users = userService.searchUsers(query, authentication.getName())
                .stream()
                .map(user -> new UserSummaryResponse(
                        user.getId(),
                        user.getUsername(),
                        user.getEmail()))
                .toList();

        return ResponseEntity.ok(users);
    }
}
