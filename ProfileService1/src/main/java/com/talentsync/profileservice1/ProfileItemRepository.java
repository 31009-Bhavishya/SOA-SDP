package com.talentsync.profileservice1;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProfileItemRepository extends JpaRepository<ProfileItem, Long> {
    Optional<ProfileItem> findFirstByEmailIgnoreCase(String email);
}
