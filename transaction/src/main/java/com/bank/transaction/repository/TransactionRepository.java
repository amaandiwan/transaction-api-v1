package com.bank.transaction.repository;

import com.bank.common_domain.entity.TransactionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<TransactionEntity, Long> {
    
    Optional<TransactionEntity> findByTransactionId(String transactionId);

    // Fetch transactions only by fromAccountId
    List<TransactionEntity> findByFromAccountId(String fromAccountId);

    List<TransactionEntity> findByFromAccountIdAndInitiatedTimestampBetween(String fromAccountId,
                                                                           LocalDateTime fromTimestamp,
                                                                           LocalDateTime toTimestamp);
    
    // Query to get max numeric part of transactionId (for generating next transaction ID)
    @Query(value = "SELECT COALESCE(MAX(CAST(SUBSTRING(transaction_id, 5) AS UNSIGNED)), 0) FROM transaction", nativeQuery = true)
    Long findMaxTransactionNumericPart();
}
