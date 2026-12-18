package com.example.tender.dto;

import com.example.tender.domain.Bid;
import com.example.tender.domain.Tender;

/** 中标公示列表行：招标项目 + 中标投标。 */
public record AwardView(Tender tender, Bid winner) {

    /** 中标供应商名称。 */
    public String winnerName() {
        return winner == null || winner.getSupplier() == null ? "-" : winner.getSupplier().getDisplayName();
    }

    /** 中标金额。 */
    public java.math.BigDecimal winnerAmount() {
        return winner == null ? null : winner.getAmount();
    }
}
