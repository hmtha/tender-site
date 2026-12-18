package com.example.tender.repository;

import com.example.tender.domain.Bid;
import com.example.tender.domain.BidStatus;
import com.example.tender.domain.Tender;
import com.example.tender.domain.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface BidRepository extends JpaRepository<Bid, Long> {

    List<Bid> findByTenderIdOrderByAmountAsc(Long tenderId);

    List<Bid> findByTenderIdAndStatusOrderByAmountAsc(Long tenderId, BidStatus status);

    List<Bid> findBySupplierIdOrderBySubmittedAtDesc(Long supplierId);

    Page<Bid> findBySupplierId(Long supplierId, Pageable pageable);

    boolean existsByTenderIdAndSupplierIdAndStatus(Long tenderId, Long supplierId, BidStatus status);

    long countByTenderId(Long tenderId);

    long countByTenderIdAndStatus(Long tenderId, BidStatus status);

    long countByStatus(BidStatus status);

    long countBySupplierId(Long supplierId);

    /**
     * 取指定供应商对指定项目的投标记录。
     *
     * <p>使用显式 JPQL 而非实体参数派生查询：实体参数派生查询在本项目中出现过
     * 绑定值错乱（把 id 同时绑定到 supplier_id）的问题，显式命名参数可彻底避免。
     */
    @Query("select b from Bid b where b.tender.id = :tenderId and b.supplier.id = :supplierId")
    Optional<Bid> findOneByTenderIdAndSupplierId(@Param("tenderId") Long tenderId,
                                                 @Param("supplierId") Long supplierId);

    /** 取“属于该供应商”的某条投标，用于越权校验。 */
    @Query("select b from Bid b where b.id = :bidId and b.supplier.id = :supplierId")
    Optional<Bid> findOwnedBid(@Param("bidId") Long bidId, @Param("supplierId") Long supplierId);

    /** 某项目当前最低有效报价。 */
    @Query("select min(b.amount) from Bid b where b.tender.id = :tenderId and b.status = com.example.tender.domain.BidStatus.SUBMITTED")
    BigDecimal findLowestActiveAmount(@Param("tenderId") Long tenderId);

    /** 兼容旧签名：按实体取投标（内部转为按 id 查询）。 */
    default Optional<Bid> findByTenderAndSupplier(Tender tender, User supplier) {
        if (tender == null || supplier == null) {
            return Optional.empty();
        }
        return findOneByTenderIdAndSupplierId(tender.getId(), supplier.getId());
    }
}
