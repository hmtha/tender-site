package com.example.tender.dto;

import com.example.tender.domain.TenderStatus;

/** 招标公告列表的查询条件。 */
public class TenderQuery {

    private String keyword;
    private String category;
    private String region;
    private TenderStatus status;

    /** 后台管理页需要看到草稿。 */
    private boolean includeDrafts = false;

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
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

    public TenderStatus getStatus() {
        return status;
    }

    public void setStatus(TenderStatus status) {
        this.status = status;
    }

    public boolean isIncludeDrafts() {
        return includeDrafts;
    }

    public void setIncludeDrafts(boolean includeDrafts) {
        this.includeDrafts = includeDrafts;
    }

    /** 是否设置了任何有效条件（用于页面显示“清除筛选”）。 */
    public boolean isEmpty() {
        return (keyword == null || keyword.isBlank()) && (category == null || category.isBlank())
                && (region == null || region.isBlank()) && status == null;
    }
}
