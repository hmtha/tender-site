package com.example.tender.service;

import com.example.tender.domain.Bid;
import com.example.tender.domain.BidStatus;
import com.example.tender.domain.Tender;
import com.example.tender.domain.User;
import com.example.tender.dto.BidForm;
import com.example.tender.repository.BidRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** 投标提交、撤回与评标数据处理。 */
@Service
@Transactional(readOnly = true)
public class BidService {

    private static final Logger log = LoggerFactory.getLogger(BidService.class);

    private final BidRepository bidRepository;
    private final TenderService tenderService;
    private final FileStorageService storageService;

    public BidService(BidRepository bidRepository,
                      TenderService tenderService,
                      FileStorageService storageService) {
        this.bidRepository = bidRepository;
        this.tenderService = tenderService;
        this.storageService = storageService;
    }

    /** 供应商提交（或撤回后重新提交）投标。 */
    @Transactional
    public Bid submit(Long tenderId, BidForm form, User supplier) {
        Tender tender = tenderService.getPublicById(tenderId);
        if (!tender.isOpenForBid()) {
            throw new BusinessException("该项目当前不在投标期内（状态：" + tender.getStatus().getLabel()
                    + "，截止时间：" + tender.getBidDeadline() + "）");
        }
        Bid existing = bidRepository.findOneByTenderIdAndSupplierId(tender.getId(), supplier.getId()).orElse(null);
        if (existing != null && existing.getStatus() != BidStatus.WITHDRAWN) {
            throw new BusinessException("您已提交过本项目的投标，不能重复提交");
        }

        boolean isNew = existing == null;
        Bid bid = isNew ? new Bid() : existing;
        bid.setTender(tender);
        bid.setSupplier(supplier);
        bid.setAmount(form.getAmount());
        bid.setDurationDays(form.getDurationDays());
        bid.setContactPerson(form.getContactPerson() == null ? supplier.getRealName() : form.getContactPerson().trim());
        bid.setContactPhone(form.getContactPhone());
        bid.setTechSpec(form.getTechSpec());
        bid.setStatus(BidStatus.SUBMITTED);
        bid.setUpdatedAt(LocalDateTime.now());
        if (isNew) {
            bid.setSubmittedAt(LocalDateTime.now());
        }

        StoredFile stored = storageService.store(form.getAttachment(), "bid");
        if (stored != null) {
            String old = bid.getAttachmentPath();
            bid.setAttachmentName(stored.originalName());
            bid.setAttachmentPath(stored.relativePath());
            if (StringUtils.hasText(old)) {
                storageService.deleteQuietly(old);
            }
        }

        Bid saved = bidRepository.save(bid);
        log.info("供应商 {} 对项目 {} 提交投标，报价 {} 元",
                supplier.getUsername(), tender.getCode(), saved.getAmount());
        return saved;
    }

    /** 供应商在投标截止前撤回自己的投标。 */
    @Transactional
    public void withdraw(Long bidId, User supplier) {
        Bid bid = getForSupplier(bidId, supplier);
        if (bid.getStatus() != BidStatus.SUBMITTED) {
            throw new BusinessException("当前状态（" + bid.getStatus().getLabel() + "）不可撤回");
        }
        if (!bid.getTender().isOpenForBid()) {
            throw new BusinessException("已过投标截止时间，无法撤回投标");
        }
        bid.setStatus(BidStatus.WITHDRAWN);
        bid.setUpdatedAt(LocalDateTime.now());
        bidRepository.save(bid);
        log.info("供应商 {} 撤回投标 {}", supplier.getUsername(), bidId);
    }

    /** 管理员评标录入：打分与备注。 */
    @Transactional
    public void updateRemark(Long bidId, Integer score, String remark) {
        Bid bid = getById(bidId);
        if (score != null && (score < 0 || score > 100)) {
            throw new BusinessException("评分需在 0-100 之间");
        }
        bid.setScore(score);
        bid.setRemark(StringUtils.hasText(remark) ? remark.trim() : null);
        bid.setUpdatedAt(LocalDateTime.now());
        bidRepository.save(bid);
    }

    // ------------------------------------------------------------------ 查询

    public Bid getById(Long id) {
        return bidRepository.findById(id)
                .orElseThrow(() -> new BusinessException("投标记录不存在"));
    }

    /** 取指定供应商自己的投标，否则抛异常（越权访问防护）。 */
    public Bid getForSupplier(Long bidId, User supplier) {
        return bidRepository.findOwnedBid(bidId, supplier.getId())
                .orElseThrow(() -> new BusinessException("投标记录不存在或不属于当前账号"));
    }

    public List<Bid> listByTender(Long tenderId) {
        return bidRepository.findByTenderIdOrderByAmountAsc(tenderId);
    }

    public List<Bid> listActiveByTender(Long tenderId) {
        return bidRepository.findByTenderIdAndStatusOrderByAmountAsc(tenderId, BidStatus.SUBMITTED);
    }

    public List<Bid> listBySupplier(Long supplierId) {
        return bidRepository.findBySupplierIdOrderBySubmittedAtDesc(supplierId);
    }

    public Page<Bid> pageBySupplier(Long supplierId, Pageable pageable) {
        return bidRepository.findBySupplierId(supplierId, pageable);
    }

    public Bid findWinner(Tender tender) {
        if (tender.getWinnerBidId() == null) {
            return null;
        }
        return bidRepository.findById(tender.getWinnerBidId()).orElse(null);
    }

    public long countByTender(Long tenderId) {
        return bidRepository.countByTenderId(tenderId);
    }

    public long countActiveByTender(Long tenderId) {
        return bidRepository.countByTenderIdAndStatus(tenderId, BidStatus.SUBMITTED);
    }

    public BigDecimal lowestActiveAmount(Long tenderId) {
        return bidRepository.findLowestActiveAmount(tenderId);
    }

    public boolean hasActiveBid(Long tenderId, Long supplierId) {
        return bidRepository.existsByTenderIdAndSupplierIdAndStatus(tenderId, supplierId, BidStatus.SUBMITTED);
    }

    public Bid findByTenderAndSupplier(Long tenderId, User supplier) {
        return bidRepository.findOneByTenderIdAndSupplierId(tenderId, supplier.getId()).orElse(null);
    }

    /** 判断当前用户是否有权下载某投标文件：本人或管理员。 */
    public boolean canAccessBidFile(Long bidId, User user) {
        if (user == null) {
            return false;
        }
        if (user.isAdmin()) {
            return true;
        }
        return bidRepository.findOwnedBid(bidId, user.getId()).isPresent();
    }
}
