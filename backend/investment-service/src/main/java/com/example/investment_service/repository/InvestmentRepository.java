package com.example.investment_service.repository;

import com.example.investment_service.model.investment.Investment;
import com.example.investment_service.model.investment.InvestmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InvestmentRepository extends JpaRepository<Investment, UUID> {
    List<Investment> findAllByIdentityUserIdOrderByCreatedAtDesc(Long identityUserId);

    Optional<Investment> findByIdAndIdentityUserId(UUID id, Long identityUserId);

    @Query(value = """
            SELECT *
            FROM investments
            WHERE id = :investmentId
              AND identity_user_id = :userId
            FOR UPDATE
            """, nativeQuery = true)
    Optional<Investment> findByIdAndIdentityUserIdForUpdate(
            @Param("investmentId") UUID investmentId,
            @Param("userId") Long userId);

    List<Investment> findAllByIdentityUserIdAndStatusOrderByCreatedAtDesc(
            Long identityUserId, InvestmentStatus status);

    boolean existsByIdentityUserIdAndProviderProductIdAndStatus(
            Long identityUserId, UUID providerProductId, InvestmentStatus status);
}
