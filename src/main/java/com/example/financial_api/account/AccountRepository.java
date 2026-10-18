package com.example.financial_api.account;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface AccountRepository extends JpaRepository<Account, Long> {

    List<Account> findByOwnerIdOrderByIdAsc(Long ownerId);

    // Searching by id AND owner at once means "someone else's account" simply does not exist
    Optional<Account> findByIdAndOwnerId(Long id, Long ownerId);

    // Same search, but it LOCKS the row until the transaction ends (SELECT ... FOR UPDATE).
    // Two simultaneous withdrawals of the same account take turns instead of both reading the
    // same balance and spending it twice.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Account a where a.id = :id and a.owner.id = :ownerId")
    Optional<Account> findByIdAndOwnerIdForUpdate(@Param("id") Long id, @Param("ownerId") Long ownerId);
}
