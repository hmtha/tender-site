package com.example.tender.domain;

/** 系统角色。 */
public enum Role {

    /** 平台管理员：发布招标、评标定标、管理用户。 */
    ADMIN("管理员"),

    /** 投标供应商：浏览公告、提交投标。 */
    BIDDER("投标供应商");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
