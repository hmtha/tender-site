package com.example.tender.web.admin;

import com.example.tender.dto.TenderQuery;
import com.example.tender.service.BidService;
import com.example.tender.service.TenderService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;

/** 后台首页：统计概览 + 待办。 */
@Controller
@RequestMapping("/admin")
public class AdminDashboardController {

    private final TenderService tenderService;
    private final BidService bidService;

    public AdminDashboardController(TenderService tenderService, BidService bidService) {
        this.tenderService = tenderService;
        this.bidService = bidService;
    }

    @GetMapping
    public String dashboard(Model model) {
        TenderQuery query = new TenderQuery();
        query.setIncludeDrafts(true);
        model.addAttribute("stats", tenderService.stats());
        model.addAttribute("pending", tenderService.pendingEvaluation());
        model.addAttribute("recentTenders", tenderService
                .search(query, PageRequest.of(0, 8, Sort.by(Sort.Direction.DESC, "updatedAt")))
                .getContent());
        return "admin/dashboard";
    }
}
