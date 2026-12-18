package com.example.tender.service;

import com.example.tender.domain.Bid;
import com.example.tender.domain.BidStatus;
import com.example.tender.domain.Tender;
import com.example.tender.domain.TenderStatus;
import com.example.tender.dto.DashboardStats;
import com.example.tender.dto.TenderForm;
import com.example.tender.dto.TenderQuery;
import com.example.tender.repository.BidRepository;
import com.example.tender.repository.TenderRepository;
import com.example.tender.repository.UserRepository;
import com.example.tender.domain.Role;
import jakarta.persistence.criteria.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 招标项目的查询、发布与状态流转。 */
@Service
@Transactional(readOnly = true)
public class TenderService {

    private static final Logger log = LoggerFactory.getLogger(TenderService.class);

    private final TenderRepository tenderRepository;
    private final BidRepository bidRepository;
    private final UserRepository userRepository;
    private final FileStorageService storageService;

    public TenderService(TenderRepository tenderRepository,
                         BidRepository bidRepository,
                         UserRepository userRepository,
                         FileStorageService storageService) {
        this.tenderRepository = tenderRepository;
        this.bidRepository = bidRepository;
        this.userRepository = userRepository;
        this.storageService = storageService;
    }

    // ------------------------------------------------------------------ 查询

    public Page<Tender> search(TenderQuery query, Pageable pageable) {
        Specification<Tender> spec = (root, cq, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (!query.isIncludeDrafts()) {
                predicates.add(cb.notEqual(root.get("status"), TenderStatus.DRAFT));
            }
            if (StringUtils.hasText(query.getKeyword())) {
                String like = "%" + query.getKeyword().trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), like),
                        cb.like(cb.lower(root.get("code")), like),
                        cb.like(cb.lower(root.get("purchaser")), like)));
            }
            if (StringUtils.hasText(query.getCategory())) {
                predicates.add(cb.equal(root.get("category"), query.getCategory().trim()));
            }
            if (StringUtils.hasText(query.getRegion())) {
                predicates.add(cb.equal(root.get("region"), query.getRegion().trim()));
            }
            if (query.getStatus() != null) {
                predicates.add(cb.equal(root.get("status"), query.getStatus()));
            }
            return predicates.isEmpty() ? cb.conjunction() : cb.and(predicates.toArray(new Predicate[0]));
        };
        return tenderRepository.findAll(spec, pageable);
    }

    /** 前台公告列表：强制排除草稿。 */
    public Page<Tender> searchPublic(TenderQuery query, Pageable pageable) {
        query.setIncludeDrafts(false);
        return search(query, pageable);
    }

    public Tender getById(Long id) {
        return tenderRepository.findById(id)
                .orElseThrow(() -> new BusinessException("招标项目不存在或已被删除"));
    }

    /** 前台访问：草稿不可见。 */
    public Tender getPublicById(Long id) {
        Tender tender = getById(id);
        if (!tender.getStatus().isPublicVisible()) {
            throw new BusinessException("该招标项目尚未发布");
        }
        return tender;
    }

    public List<Tender> latest(int limit) {
        return tenderRepository.findTop6ByStatusNotOrderByPublishTimeDesc(TenderStatus.DRAFT)
                .stream().limit(limit).toList();
    }

    /** 中标公示列表：仅已定标的项目。 */
    public Page<Tender> searchAwarded(Pageable pageable) {
        return tenderRepository.findByStatusAndAwardTimeIsNotNullOrderByAwardTimeDesc(TenderStatus.AWARDED, pageable);
    }

    /** 待开标项目（已截止 / 评标中），后台待办。 */
    public List<Tender> pendingEvaluation() {
        return tenderRepository.findByStatusIn(List.of(TenderStatus.BIDDING_CLOSED, TenderStatus.EVALUATING));
    }

    public List<String> allCategories() {
        List<String> categories = tenderRepository.findDistinctCategories();
        return categories.isEmpty() ? List.of("工程", "货物", "服务") : categories;
    }

    /** 前台筛选项：已发布项目出现过的地区。 */
    public List<String> allRegions() {
        return tenderRepository.findDistinctRegions();
    }

    // ------------------------------------------------------------------ 增改

    @Transactional
    public Tender save(TenderForm form, String operatorUsername, MultipartFile attachment) {
        Tender tender;
        boolean isNew = form.getId() == null;
        if (isNew) {
            tender = new Tender();
            tender.setCreatedBy(operatorUsername);
            tender.setStatus(TenderStatus.DRAFT);
        } else {
            tender = getById(form.getId());
            if (tender.getStatus() == TenderStatus.AWARDED) {
                throw new BusinessException("已定标项目不可再修改");
            }
        }

        String code = StringUtils.hasText(form.getCode()) ? form.getCode().trim() : tender.getCode();
        if (!StringUtils.hasText(code)) {
            code = generateCode();
        }
        if (isNew || !code.equals(tender.getCode())) {
            final Long currentId = tender.getId();
            final String newCode = code;
            tenderRepository.findByCode(newCode).ifPresent(other -> {
                if (!other.getId().equals(currentId)) {
                    throw new BusinessException("项目编号 " + newCode + " 已存在");
                }
            });
        }
        tender.setCode(code);

        tender.setTitle(form.getTitle().trim());
        tender.setCategory(form.getCategory());
        tender.setRegion(trimToNull(form.getRegion()));
        tender.setPurchaser(form.getPurchaser().trim());
        tender.setAgency(trimToNull(form.getAgency()));
        tender.setBudget(form.getBudget());
        tender.setDeposit(form.getDeposit());
        tender.setPublishTime(form.getPublishTime() != null ? form.getPublishTime() : LocalDateTime.now());
        tender.setBidDeadline(form.getBidDeadline());
        tender.setOpenTime(form.getOpenTime());
        tender.setSummary(trimToNull(form.getSummary()));
        tender.setContent(form.getContent());
        tender.setContactPerson(trimToNull(form.getContactPerson()));
        tender.setContactPhone(trimToNull(form.getContactPhone()));

        StoredFile stored = storageService.store(attachment, "tender");
        if (stored != null) {
            String old = tender.getAttachmentPath();
            tender.setAttachmentName(stored.originalName());
            tender.setAttachmentPath(stored.relativePath());
            if (old != null) {
                storageService.deleteQuietly(old);
            }
        }
        Tender saved = tenderRepository.save(tender);
        log.info("{} 招标项目 {} - {}", isNew ? "新建" : "更新", saved.getCode(), saved.getTitle());
        return saved;
    }

    // ------------------------------------------------------------------ 状态流转

    @Transactional
    public void publish(Long id) {
        Tender tender = getById(id);
        if (tender.getStatus() != TenderStatus.DRAFT) {
            throw new BusinessException("只有草稿状态的项目可以发布");
        }
        if (tender.getBidDeadline().isBefore(LocalDateTime.now())) {
            throw new BusinessException("投标截止时间已过，请先修改截止时间再发布");
        }
        tender.setStatus(TenderStatus.PUBLISHED);
        if (tender.getPublishTime() == null || tender.getPublishTime().isAfter(LocalDateTime.now())) {
            tender.setPublishTime(LocalDateTime.now());
        }
        tenderRepository.save(tender);
        log.info("发布招标项目: {} - {}", tender.getCode(), tender.getTitle());
    }

    @Transactional
    public void closeBidding(Long id) {
        Tender tender = getById(id);
        if (tender.getStatus() != TenderStatus.PUBLISHED) {
            throw new BusinessException("只有“招标中”的项目可以截止投标");
        }
        tender.setStatus(TenderStatus.BIDDING_CLOSED);
        tenderRepository.save(tender);
        log.info("截止投标: {}", tender.getCode());
    }

    @Transactional
    public void startEvaluation(Long id) {
        Tender tender = getById(id);
        if (tender.getStatus() != TenderStatus.BIDDING_CLOSED) {
            throw new BusinessException("只有“已截止”的项目可以进入评标");
        }
        tender.setStatus(TenderStatus.EVALUATING);
        tenderRepository.save(tender);
    }

    @Transactional
    public void cancel(Long id) {
        Tender tender = getById(id);
        if (tender.getStatus().isFinal()) {
            throw new BusinessException("项目已定标或已取消，无法再取消");
        }
        tender.setStatus(TenderStatus.CANCELLED);
        tenderRepository.save(tender);
        // 有效投标一并作废
        for (Bid bid : bidRepository.findByTenderIdAndStatusOrderByAmountAsc(id, BidStatus.SUBMITTED)) {
            bid.setStatus(BidStatus.LOST);
            bid.setRemark("项目已取消");
            bidRepository.save(bid);
        }
        log.info("取消招标项目: {}", tender.getCode());
    }

    /**
     * 定标：写入中标供应商、生成中标公示，并把其余有效投标置为未中标。
     *
     * @param awardNotice 公示正文，为空时自动生成
     */
    @Transactional
    public void award(Long tenderId, Long bidId, String awardNotice, Integer score, String remark) {
        Tender tender = getById(tenderId);
        if (tender.getStatus() == TenderStatus.AWARDED) {
            throw new BusinessException("该项目已完成定标，如需变更请先取消定标");
        }
        if (tender.getStatus() == TenderStatus.DRAFT || tender.getStatus() == TenderStatus.CANCELLED) {
            throw new BusinessException("草稿或已取消的项目不能定标");
        }
        Bid winner = bidRepository.findById(bidId)
                .orElseThrow(() -> new BusinessException("投标记录不存在"));
        if (!winner.getTender().getId().equals(tenderId)) {
            throw new BusinessException("该投标不属于当前招标项目");
        }
        if (winner.getStatus() == BidStatus.WITHDRAWN) {
            throw new BusinessException("该投标已撤回，不能作为中标候选人");
        }

        winner.setStatus(BidStatus.WON);
        if (score != null) {
            winner.setScore(score);
        }
        if (StringUtils.hasText(remark)) {
            winner.setRemark(remark.trim());
        }
        winner.setUpdatedAt(LocalDateTime.now());
        bidRepository.save(winner);

        for (Bid bid : bidRepository.findByTenderIdOrderByAmountAsc(tenderId)) {
            if (bid.getId().equals(winner.getId())) {
                continue;
            }
            if (bid.getStatus() == BidStatus.SUBMITTED) {
                bid.setStatus(BidStatus.LOST);
                bid.setUpdatedAt(LocalDateTime.now());
                bidRepository.save(bid);
            }
        }

        tender.setWinnerBidId(winner.getId());
        tender.setAwardTime(LocalDateTime.now());
        tender.setStatus(TenderStatus.AWARDED);
        tender.setAwardNotice(StringUtils.hasText(awardNotice) ? awardNotice.trim() : defaultAwardNotice(tender, winner));
        tenderRepository.save(tender);
        log.info("项目 {} 定标，中标供应商: {}", tender.getCode(), winner.getSupplier().getDisplayName());
    }

    private String defaultAwardNotice(Tender tender, Bid winner) {
        return """
                %s（项目编号：%s）于 %s 完成评标定标工作。经评标委员会评审，确定 %s 为中标供应商，
                中标金额为人民币 %s 元。现予以公示，公示期 3 个工作日。
                各有关当事人对中标结果有异议的，可在公示期内以书面形式向招标人提出质疑。
                """.formatted(tender.getTitle(), tender.getCode(),
                LocalDate.now(), winner.getSupplier().getDisplayName(),
                winner.getAmount().toPlainString());
    }

    @Transactional
    public void delete(Long id) {
        Tender tender = getById(id);
        long bids = bidRepository.countByTenderId(id);
        if (bids > 0) {
            throw new BusinessException("该项目已有 " + bids + " 条投标记录，不能删除。如需终止请使用“取消项目”");
        }
        if (StringUtils.hasText(tender.getAttachmentPath())) {
            storageService.deleteQuietly(tender.getAttachmentPath());
        }
        tenderRepository.delete(tender);
        log.info("删除招标项目: {}", tender.getCode());
    }

    /** 把已过投标截止时间但仍显示“招标中”的项目自动置为“已截止”。 */
    @Transactional
    public int closeExpiredTenders() {
        List<Tender> expired = tenderRepository.findByStatusAndBidDeadlineBefore(
                TenderStatus.PUBLISHED, LocalDateTime.now());
        for (Tender tender : expired) {
            tender.setStatus(TenderStatus.BIDDING_CLOSED);
            tenderRepository.save(tender);
            log.info("自动截止投标: {} - {}", tender.getCode(), tender.getTitle());
        }
        return expired.size();
    }

    // ------------------------------------------------------------------ 统计

    public DashboardStats stats() {
        BigDecimal budget = tenderRepository.sumActiveBudget();
        return new DashboardStats(
                tenderRepository.count(),
                tenderRepository.countByStatus(TenderStatus.PUBLISHED),
                tenderRepository.countByStatus(TenderStatus.BIDDING_CLOSED),
                tenderRepository.countByStatus(TenderStatus.AWARDED),
                tenderRepository.countByStatus(TenderStatus.DRAFT),
                tenderRepository.countByStatus(TenderStatus.CANCELLED),
                bidRepository.count(),
                bidRepository.countByStatus(BidStatus.SUBMITTED),
                userRepository.countByRole(Role.BIDDER),
                budget == null ? BigDecimal.ZERO : budget);
    }

    /** 前台展示用统计。 */
    public long countOpenTenders() {
        return tenderRepository.countByStatus(TenderStatus.PUBLISHED);
    }

    public long countAwarded() {
        return tenderRepository.countByStatus(TenderStatus.AWARDED);
    }

    // ------------------------------------------------------------------ 工具

    private String generateCode() {
        String prefix = "ZB-" + LocalDate.now().getYear() + "-";
        long seq = tenderRepository.countByCodePrefix(prefix) + 1;
        String code = prefix + String.format("%04d", seq);
        while (tenderRepository.existsByCode(code)) {
            seq++;
            code = prefix + String.format("%04d", seq);
        }
        return code;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /** 便捷分页构造：按发布时间倒序。 */
    public static Pageable byPublishTimeDesc(int page, int size) {
        return PageRequest.of(Math.max(page, 0), size, Sort.by(Sort.Direction.DESC, "publishTime", "id"));
    }
}
