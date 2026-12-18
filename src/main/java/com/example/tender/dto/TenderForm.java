package com.example.tender.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 招标项目的新建 / 编辑表单。 */
public class TenderForm {

    /** 编辑时回填主键。 */
    private Long id;

    /** 留空则自动生成 ZB-yyyy-#### 形式的编号。 */
    @Size(max = 40, message = "项目编号不能超过 40 个字符")
    private String code;

    @NotBlank(message = "项目名称不能为空")
    @Size(max = 200, message = "项目名称不能超过 200 个字符")
    private String title;

    @NotBlank(message = "请选择项目类别")
    private String category = "货物";

    @Size(max = 60, message = "地区不能超过 60 个字符")
    private String region;

    @NotBlank(message = "招标人不能为空")
    @Size(max = 150, message = "招标人不能超过 150 个字符")
    private String purchaser;

    @Size(max = 150, message = "代理机构不能超过 150 个字符")
    private String agency;

    @DecimalMin(value = "0", message = "预算金额不能为负数")
    private BigDecimal budget;

    @DecimalMin(value = "0", message = "投标保证金不能为负数")
    private BigDecimal deposit;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime publishTime;

    @NotNull(message = "投标截止时间不能为空")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime bidDeadline;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime openTime;

    @Size(max = 500, message = "公告摘要不能超过 500 个字符")
    private String summary;

    private String content;

    @Size(max = 50, message = "联系人不能超过 50 个字符")
    private String contactPerson;

    @Size(max = 30, message = "联系电话不能超过 30 个字符")
    private String contactPhone;

    /** 招标文件（新建/编辑时可选上传，留空表示保留原附件）。 */
    private org.springframework.web.multipart.MultipartFile attachment;

    /** 跨字段校验：截止时间不能早于当前时间，开标时间不能早于截止时间。 */
    @AssertTrue(message = "投标截止时间必须晚于当前时间")
    public boolean isDeadlineInFuture() {
        // 编辑既有项目时允许保留历史时间，此处仅在新建场景强校验，由 Service 兜底。
        return bidDeadline == null || bidDeadline.isAfter(LocalDateTime.now().minusMinutes(1));
    }

    @AssertTrue(message = "开标时间不能早于投标截止时间")
    public boolean isOpenTimeAfterDeadline() {
        if (openTime == null || bidDeadline == null) {
            return true;
        }
        return !openTime.isBefore(bidDeadline);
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

    public org.springframework.web.multipart.MultipartFile getAttachment() {
        return attachment;
    }

    public void setAttachment(org.springframework.web.multipart.MultipartFile attachment) {
        this.attachment = attachment;
    }
}
