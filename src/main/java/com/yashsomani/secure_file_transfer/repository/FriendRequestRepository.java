package com.yashsomani.secure_file_transfer.repository;

import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.entity.FriendRequest;
import com.yashsomani.secure_file_transfer.entity.FriendRequest.Status;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FriendRequestRepository
        extends JpaRepository<FriendRequest, Long> {

    List<FriendRequest> findByRecipientAndStatus(
            User recipient, Status status);

    List<FriendRequest> findBySenderAndStatus(
            User sender, Status status);

    Optional<FriendRequest> findBySenderAndRecipient(
            User sender, User recipient);

    boolean existsBySenderAndRecipientAndStatus(
            User sender, User recipient, Status status);
}
