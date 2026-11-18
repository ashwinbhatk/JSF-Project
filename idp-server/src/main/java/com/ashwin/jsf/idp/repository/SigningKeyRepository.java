package com.ashwin.jsf.idp.repository;

import com.ashwin.jsf.idp.entity.*;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SigningKeyRepository extends JpaRepository<SigningKey, Long> {
    Optional<SigningKey> findByKid(String kid);
    List<SigningKey> findByStatus(SigningKeyStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select k from SigningKey k where k.activeSlot = true")
    Optional<SigningKey> findActiveForUpdate();
}
