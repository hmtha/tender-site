package com.example.tender.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;

/** 供应商投标表单。 */
public class BidForm {

    @NotNull(message = "投标报价不能为空")
    @DecimalMin(value = "0.01", message = "投标报价必须大于 0")
    private BigDecimal amount;

    @Min(value = 1, message = "工期至少 1 天")
    @Max(value = 3650, message = "工期不能超过 3650 天")
    private Integer durationDays;

    @NotBlank(message = "联系人不能为空")
    @Size(max = 50, message = "联系人不能超过 50 个字符")
    private String contactPerson;

    @Size(max = 30, message = "联系电话不能超过 30 个字符")
    private String contactPhone;

    @Size(max = 5000, message = "技术方案不能超过 5000 个字符")
    private String techSpec;

    /** 投标文件（可选，允许 pdf/doc/zip 等）。 */
    private MultipartFile attachment;

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public Integer getDurationDays() {
        return durationDays;
    }

    public void setDurationDays(Integer durationDays) {
        this.durationDays = durationDays;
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

    public String getTechSpec() {
        return techSpec;
    }

    public void setTechSpec(String techSpec) {
        this.techSpec = techSpec;
    }

    public MultipartFile getAttachment() {
        return attachment;
    }

    public void setAttachment(MultipartFile attachment) {
        this.attachment = attachment;
    }
}
