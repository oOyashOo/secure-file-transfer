
package com.yashsomani.secure_file_transfer.service;

import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.entity.FriendRequest;
import com.yashsomani.secure_file_transfer.entity.FriendRequest.Status;
import com.yashsomani.secure_file_transfer.repository.FriendRequestRepository;
import com.yashsomani.secure_file_transfer.repository.UserRepository;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class FriendService {

    private final FriendRequestRepository friendRequestRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public FriendService(
            FriendRequestRepository friendRequestRepository,
            UserRepository userRepository,
            NotificationService notificationService) {

        this.friendRequestRepository = friendRequestRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    @PreAuthorize("authentication.name == #senderEmail")
    public FriendRequest sendRequest(
            String senderEmail, String recipientEmail) {

        User sender = getUser(senderEmail);
        User recipient = getUser(recipientEmail);

        if (sender.getId().equals(recipient.getId())) {
            throw new IllegalArgumentException(
                    "You cannot send a request to yourself.");
        }

        if (areFriends(sender, recipient)) {
            throw new IllegalArgumentException(
                    "You are already friends.");
        }

        Optional<FriendRequest> existing =
                friendRequestRepository.findBySenderAndRecipient(
                        sender, recipient);

        FriendRequest savedRequest;

        if (existing.isPresent()) {
            FriendRequest request = existing.get();

            if (request.getStatus() == Status.PENDING) {
                throw new IllegalArgumentException(
                        "Friend request already sent.");
            }

            request.setStatus(Status.PENDING);
            request.setCreatedAt(LocalDateTime.now());

            savedRequest = friendRequestRepository.save(request);

        } else {

            if (friendRequestRepository
                    .existsBySenderAndRecipientAndStatus(
                            recipient, sender, Status.PENDING)) {

                throw new IllegalArgumentException(
                        "This user has already sent you a request.");
            }

            savedRequest = friendRequestRepository.save(
                    new FriendRequest(sender, recipient));
        }

        notificationService.createNotification(
                recipient.getEmail(),
                "FRIEND_REQUEST",
                sender.getUsername() + " sent you a friend request."
        );

        return savedRequest;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #email")
    public List<FriendRequest> getReceivedRequests(String email) {
        User user = getUser(email);

        return friendRequestRepository.findByRecipientAndStatus(
                user, Status.PENDING);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #email")
    public List<FriendRequest> getSentRequests(String email) {
        User user = getUser(email);

        return friendRequestRepository.findBySenderAndStatus(
                user, Status.PENDING);
    }

    @PreAuthorize("authentication.name == #recipientEmail")
    public void acceptRequest(Long requestId, String recipientEmail) {

        FriendRequest request = getPendingRequest(requestId);
        User recipient = getUser(recipientEmail);

        if (!request.getRecipient().getId().equals(recipient.getId())) {
            throw new IllegalArgumentException(
                    "You are not authorized to accept this request.");
        }

        request.setStatus(Status.ACCEPTED);

        notificationService.createNotification(
                request.getSender().getEmail(),
                "FRIEND_REQUEST_ACCEPTED",
                recipient.getUsername() + " accepted your friend request."
        );
    }

    @PreAuthorize("authentication.name == #recipientEmail")
    public void rejectRequest(Long requestId, String recipientEmail) {

        FriendRequest request = getPendingRequest(requestId);
        User recipient = getUser(recipientEmail);

        if (!request.getRecipient().getId().equals(recipient.getId())) {
            throw new IllegalArgumentException(
                    "You are not authorized to reject this request.");
        }

        request.setStatus(Status.REJECTED);

        notificationService.createNotification(
                request.getSender().getEmail(),
                "FRIEND_REQUEST_REJECTED",
                recipient.getUsername() + " rejected your friend request."
        );
    }

    @PreAuthorize("authentication.name == #senderEmail")
    public void cancelRequest(Long requestId, String senderEmail) {

        FriendRequest request = getPendingRequest(requestId);
        User sender = getUser(senderEmail);

        if (!request.getSender().getId().equals(sender.getId())) {
            throw new IllegalArgumentException(
                    "You are not authorized to cancel this request.");
        }

        friendRequestRepository.delete(request);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #email")
    public List<User> getFriends(String email) {

        User user = getUser(email);
        List<User> friends = new ArrayList<>();

        for (FriendRequest request :
                friendRequestRepository.findBySenderAndStatus(
                        user, Status.ACCEPTED)) {
            friends.add(request.getRecipient());
        }

        for (FriendRequest request :
                friendRequestRepository.findByRecipientAndStatus(
                        user, Status.ACCEPTED)) {
            friends.add(request.getSender());
        }

        return friends;
    }

    @PreAuthorize("authentication.name == #email")
    public void removeFriend(Long friendId, String email) {

        User user = getUser(email);

        User friend = userRepository.findById(friendId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Friend not found."));

        FriendRequest relationship =
                findAcceptedRelationship(user, friend);

        if (relationship == null) {
            throw new IllegalArgumentException(
                    "This user is not your friend.");
        }

        friendRequestRepository.delete(relationship);
    }

    private FriendRequest findAcceptedRelationship(
            User user, User friend) {

        Optional<FriendRequest> sent =
                friendRequestRepository.findBySenderAndRecipient(
                        user, friend);

        if (sent.isPresent()
                && sent.get().getStatus() == Status.ACCEPTED) {
            return sent.get();
        }

        Optional<FriendRequest> received =
                friendRequestRepository.findBySenderAndRecipient(
                        friend, user);

        if (received.isPresent()
                && received.get().getStatus() == Status.ACCEPTED) {
            return received.get();
        }

        return null;
    }

    private boolean areFriends(User first, User second) {
        return findAcceptedRelationship(first, second) != null;
    }

    private FriendRequest getPendingRequest(Long requestId) {

        FriendRequest request = friendRequestRepository.findById(requestId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Friend request not found."));

        if (request.getStatus() != Status.PENDING) {
            throw new IllegalArgumentException(
                    "This request is no longer pending.");
        }

        return request;
    }

    private User getUser(String email) {

        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found."));
    }
}
