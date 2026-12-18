package com.example.tender.domain;

/** 投标记录状态。 */
public enum BidStatus {

    SUBMITTED("已提交"),
    WITHDRAWN("已撤回"),
    WON("中标"),
    LOST("未中标");

    private final String label;

    BidStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** 是否处于有效（参与评标）状态。 */
    public boolean isActive() {
        return this == SUBMITTED;
    }
}
