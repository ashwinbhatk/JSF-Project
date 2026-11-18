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

public interface TokenFamilyRepository extends JpaRepository<TokenFamily, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from TokenFamily f where f.id = :id")
    Optional<TokenFamily> findForUpdateById(@Param("id") String id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update TokenFamily f set f.revokedAt = :now, f.version = f.version + 1 "
            + "where f.client.id = :clientId and f.revokedAt is null")
    int revokeByClient(@Param("clientId") Long clientId, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update TokenFamily f set f.revokedAt = :now, f.version = f.version + 1 "
            + "where f.user.id = :userId and f.revokedAt is null")
    int revokeByUser(@Param("userId") Long userId, @Param("now") Instant now);
}
