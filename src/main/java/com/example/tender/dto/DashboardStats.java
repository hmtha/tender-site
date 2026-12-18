package com.example.tender.dto;

import java.math.BigDecimal;

/** 后台首页统计卡片数据。 */
public record DashboardStats(
        long totalTenders,
        long openTenders,
        long closedTenders,
        long awardedTenders,
        long draftTenders,
        long cancelledTenders,
        long totalBids,
        long activeBids,
        long supplierCount,
        BigDecimal activeBudget) {
}
