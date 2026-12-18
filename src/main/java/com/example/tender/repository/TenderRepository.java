package com.example.tender.repository;

import com.example.tender.domain.Tender;
import com.example.tender.domain.TenderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface TenderRepository extends JpaRepository<Tender, Long>, JpaSpecificationExecutor<Tender> {

    Optional<Tender> findByCode(String code);

    boolean existsByCode(String code);

    Page<Tender> findByStatus(TenderStatus status, Pageable pageable);

    Page<Tender> findByStatusAndAwardTimeIsNotNullOrderByAwardTimeDesc(TenderStatus status, Pageable pageable);

    List<Tender> findTop6ByStatusNotOrderByPublishTimeDesc(TenderStatus status);

    /** 已过投标截止时间但仍处于“招标中”的项目，用于定时把状态翻转为“已截止”。 */
    List<Tender> findByStatusAndBidDeadlineBefore(TenderStatus status, LocalDateTime time);

    long countByStatus(TenderStatus status);

    /** 待开标（已截止但未定标）的项目。 */
    List<Tender> findByStatusIn(List<TenderStatus> statuses);

    long countByStatusIn(List<TenderStatus> statuses);

    @Query("select coalesce(sum(t.budget), 0) from Tender t where t.status <> com.example.tender.domain.TenderStatus.DRAFT "
            + "and t.status <> com.example.tender.domain.TenderStatus.CANCELLED")
    java.math.BigDecimal sumActiveBudget();

    /** 项目编号自动生成：ZB-yyyy-#### 。 */
    @Query("select count(t) from Tender t where t.code like concat(:prefix, '%')")
    long countByCodePrefix(String prefix);

    /** 前台筛选项：已发布项目出现过的地区。 */
    @Query("select distinct t.region from Tender t where t.region is not null and t.region <> '' "
            + "and t.status <> com.example.tender.domain.TenderStatus.DRAFT order by t.region")
    List<String> findDistinctRegions();

    @Query("select distinct t.category from Tender t where t.category is not null and t.category <> '' order by t.category")
    List<String> findDistinctCategories();
}
