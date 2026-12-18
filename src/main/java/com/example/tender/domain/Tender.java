package com.example.tender.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 招标项目（招标公告）。 */
@Entity
@Table(name = "tender",
        uniqueConstraints = @UniqueConstraint(name = "uk_tender_code", columnNames = "code"),
        indexes = {
                @jakarta.persistence.Index(name = "idx_tender_status", columnList = "status"),
                @jakarta.persistence.Index(name = "idx_tender_deadline", columnList = "bid_deadline")
        })
public class Tender {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 项目编号，如 ZB-2026-0001。 */
    @Column(name = "code", nullable = false, length = 40)
    private String code;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    /** 项目类别：工程 / 货物 / 服务。 */
    @Column(name = "category", nullable = false, length = 30)
    private String category;

    /** 项目所在地区。 */
    @Column(name = "region", length = 60)
    private String region;

    /** 招标人（采购单位）。 */
    @Column(name = "purchaser", nullable = false, length = 150)
    private String purchaser;

    /** 招标代理机构。 */
    @Column(name = "agency", length = 150)
    private String agency;

    /** 招标控制价 / 预算金额（元）。 */
    @Column(name = "budget", precision = 18, scale = 2)
    private BigDecimal budget;

    /** 投标保证金（元）。 */
    @Column(name = "deposit", precision = 18, scale = 2)
    private BigDecimal deposit;

    @Column(name = "publish_time")
    private LocalDateTime publishTime;

    /** 投标截止时间，过期后不可再投标。 */
    @Column(name = "bid_deadline", nullable = false)
    private LocalDateTime bidDeadline;

    /** 开标时间。 */
    @Column(name = "open_time")
    private LocalDateTime openTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private TenderStatus status = TenderStatus.DRAFT;

    /** 公告摘要，列表页展示。 */
    @Column(name = "summary", length = 500)
    private String summary;

    /** 公告正文。 */
    @Lob
    @Column(name = "content")
    private String content;

    @Column(name = "contact_person", length = 50)
    private String contactPerson;

    @Column(name = "contact_phone", length = 30)
    private String contactPhone;

    /** 招标文件原始文件名。 */
    @Column(name = "attachment_name", length = 255)
    private String attachmentName;

    /** 招标文件在服务器上的存储路径。 */
    @Column(name = "attachment_path", length = 500)
    private String attachmentPath;

    /** 中标供应商的投标记录 ID。 */
    @Column(name = "winner_bid_id")
    private Long winnerBidId;

    /** 中标公示正文。 */
    @Lob
    @Column(name = "award_notice")
    private String awardNotice;

    @Column(name = "award_time")
    private LocalDateTime awardTime;

    @Column(name = "created_by", length = 50)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at")
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PreUpdate
    void touch() {
        this.updatedAt = LocalDateTime.now();
    }

    /** 当前是否处于可投标窗口（状态允许且未过截止时间）。 */
    public boolean isOpenForBid() {
        return status != null && status.isBiddable()
                && bidDeadline != null && LocalDateTime.now().isBefore(bidDeadline);
    }

    /** 剩余可投标时长描述，用于页面倒计时文案。 */
    public String getDeadlineHint() {
        if (bidDeadline == null) {
            return "-";
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isAfter(bidDeadline)) {
            return "已截止";
        }
        java.time.Duration d = java.time.Duration.between(now, bidDeadline);
        long days = d.toDays();
        long hours = d.toHours() % 24;
        if (days > 0) {
            return "剩余 " + days + " 天 " + hours + " 小时";
        }
        long minutes = d.toMinutes() % 60;
        return "剩余 " + hours + " 小时 " + minutes + " 分钟";
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }

    public String getPurchaser() {
        return purchaser;
    }

    public void setPurchaser(String purchaser) {
        this.purchaser = purchaser;
    }

    public String getAgency() {
        return agency;
    }

    public void setAgency(String agency) {
        this.agency = agency;
    }

    public BigDecimal getBudget() {
        return budget;
    }

    public void setBudget(BigDecimal budget) {
        this.budget = budget;
    }

    public BigDecimal getDeposit() {
        return deposit;
    }

    public void setDeposit(BigDecimal deposit) {
        this.deposit = deposit;
    }

    public LocalDateTime getPublishTime() {
        return publishTime;
    }

    public void setPublishTime(LocalDateTime publishTime) {
        this.publishTime = publishTime;
    }

    public LocalDateTime getBidDeadline() {
        return bidDeadline;
    }

    public void setBidDeadline(LocalDateTime bidDeadline) {
        this.bidDeadline = bidDeadline;
    }

    public LocalDateTime getOpenTime() {
        return openTime;
    }

    public void setOpenTime(LocalDateTime openTime) {
        this.openTime = openTime;
    }

    public TenderStatus getStatus() {
        return status;
    }

    public void setStatus(TenderStatus status) {
        this.status = status;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getContactPerson() {
        return contactPerson;
    }

    public void setContactPerson(String contactPerson) {
        this.contactPerson = contactPerson;
    }

    public String getContactPhone() {
        return contactPhone;
    }

    public void setContactPhone(String contactPhone) {
        this.contactPhone = contactPhone;
    }

    public String getAttachmentName() {
        return attachmentName;
    }

    public void setAttachmentName(String attachmentName) {
        this.attachmentName = attachmentName;
    }

    public String getAttachmentPath() {
        return attachmentPath;
    }

    public void setAttachmentPath(String attachmentPath) {
        this.attachmentPath = attachmentPath;
    }

    public Long getWinnerBidId() {
        return winnerBidId;
    }

    public void setWinnerBidId(Long winnerBidId) {
        this.winnerBidId = winnerBidId;
    }

    public String getAwardNotice() {
        return awardNotice;
    }

    public void setAwardNotice(String awardNotice) {
        this.awardNotice = awardNotice;
    }

    public LocalDateTime getAwardTime() {
        return awardTime;
    }

    public void setAwardTime(LocalDateTime awardTime) {
        this.awardTime = awardTime;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
