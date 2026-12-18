package com.example.tender.domain;

/**
 * 招标项目状态机。
 *
 * <pre>
 * DRAFT ──发布──▶ PUBLISHED ──截止/手动关闭──▶ BIDDING_CLOSED ──开始评标──▶ EVALUATING ──定标──▶ AWARDED
 *   │                 │                              │                          │
 *   └─────────────────┴──────────────取消─────────────┴──────────────────────────┴──▶ CANCELLED
 * </pre>
 */
public enum TenderStatus {

    DRAFT("草稿"),
    PUBLISHED("招标中"),
    BIDDING_CLOSED("已截止"),
    EVALUATING("评标中"),
    AWARDED("已定标"),
    CANCELLED("已取消");

    private final String label;

    TenderStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** 该状态下是否允许供应商提交投标。 */
    public boolean isBiddable() {
        return this == PUBLISHED;
    }

    /** 是否是对外公开可见的状态。 */
    public boolean isPublicVisible() {
        return this != DRAFT;
    }

    /** 是否为终态。 */
    public boolean isFinal() {
        return this == AWARDED || this == CANCELLED;
    }
}
