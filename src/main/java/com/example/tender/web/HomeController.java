package com.example.tender.web;

import com.example.tender.domain.Tender;
import com.example.tender.dto.AwardView;
import com.example.tender.service.BidService;
import com.example.tender.service.TenderService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/** 首页与中标公示（公开访问）。 */
@Controller
public class HomeController {

    private final TenderService tenderService;
    private final BidService bidService;

    public HomeController(TenderService tenderService, BidService bidService) {
        this.tenderService = tenderService;
        this.bidService = bidService;
    }

    @GetMapping("/")
    public String index(Model model) {
        model.addAttribute("latestTenders", tenderService.latest(6));
        model.addAttribute("openCount", tenderService.countOpenTenders());
        model.addAttribute("awardedCount", tenderService.countAwarded());
        model.addAttribute("stats", tenderService.stats());
        model.addAttribute("recentAwards", toAwardViews(tenderService.searchAwarded(PageRequest.of(0, 5))));
        return "index";
    }

    @GetMapping("/awards")
    public String awards(@RequestParam(defaultValue = "0") int page, Model model) {
        Page<Tender> result = tenderService.searchAwarded(TenderService.byPublishTimeDesc(page, 10));
        model.addAttribute("page", result);
        model.addAttribute("awards", toAwardViews(result));
        return "award-list";
    }

    private List<AwardView> toAwardViews(Page<Tender> page) {
        return page.getContent().stream()
                .map(t -> new AwardView(t, bidService.findWinner(t)))
                .toList();
    }
}
