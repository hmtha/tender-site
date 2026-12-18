package com.example.tender.web;

import com.example.tender.domain.Tender;
import com.example.tender.domain.User;
import com.example.tender.dto.TenderQuery;
import com.example.tender.security.CurrentUser;
import com.example.tender.service.BidService;
import com.example.tender.service.TenderService;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** 前台招标公告列表与详情。 */
@Controller
@RequestMapping("/tenders")
public class TenderController {

    private final TenderService tenderService;
    private final BidService bidService;

    public TenderController(TenderService tenderService, BidService bidService) {
        this.tenderService = tenderService;
        this.bidService = bidService;
    }

    @GetMapping
    public String list(@ModelAttribute("query") TenderQuery query,
                       @RequestParam(defaultValue = "0") int page,
                       Model model) {
        Page<Tender> result = tenderService.searchPublic(query, TenderService.byPublishTimeDesc(page, 10));
        model.addAttribute("page", result);
        model.addAttribute("categories", tenderService.allCategories());
        model.addAttribute("regions", tenderService.allRegions());
        return "tender/list";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id,
                         @CurrentUser(required = false) User currentUser,
                         Model model) {
        Tender tender = tenderService.getPublicById(id);
        model.addAttribute("tender", tender);
        model.addAttribute("bidCount", bidService.countByTender(id));
        model.addAttribute("activeBidCount", bidService.countActiveByTender(id));
        model.addAttribute("winner", bidService.findWinner(tender));
        if (currentUser != null) {
            model.addAttribute("myBid", bidService.findByTenderAndSupplier(id, currentUser));
        }
        return "tender/detail";
    }
}
