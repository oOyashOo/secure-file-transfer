
package com.yashsomani.secure_file_transfer.repository;

import com.yashsomani.secure_file_transfer.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    Optional<User> findByUsername(String username);

    Optional<User> findByGoogleSub(String googleSub);

    boolean existsByEmail(String email);

    boolean existsByUsername(String username);

    List<User> findTop10ByUsernameContainingIgnoreCaseOrEmailContainingIgnoreCase(
            String username,
            String email
    );
}
