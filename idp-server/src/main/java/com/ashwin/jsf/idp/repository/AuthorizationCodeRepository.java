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

public interface AuthorizationCodeRepository extends JpaRepository<AuthorizationCode, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from AuthorizationCode c where c.codeHash = :hash")
    Optional<AuthorizationCode> findForUpdateByHash(@Param("hash") byte[] hash);
}
