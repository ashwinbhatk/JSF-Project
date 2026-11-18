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

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    @Query("select t.family.id from RefreshToken t where t.tokenHash = :hash")
    Optional<String> findFamilyIdByHash(@Param("hash") byte[] hash);

    // Lock the family first, then this row, in the calling service transaction.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from RefreshToken t where t.tokenHash = :hash")
    Optional<RefreshToken> findForUpdateByHash(@Param("hash") byte[] hash);
}
