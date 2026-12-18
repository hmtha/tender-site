package com.example.tender.web.admin;

import com.example.tender.service.BidService;
import com.example.tender.service.BusinessException;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 后台：评标录入（打分与备注）。 */
@Controller
@RequestMapping("/admin/bids")
public class AdminBidController {

    private final BidService bidService;

    public AdminBidController(BidService bidService) {
        this.bidService = bidService;
    }

    @PostMapping("/{bidId}/remark")
    public String remark(@PathVariable Long bidId,
                         @RequestParam Long tenderId,
                         @RequestParam(required = false) Integer score,
                         @RequestParam(required = false) String remark,
                         RedirectAttributes ra) {
        try {
            bidService.updateRemark(bidId, score, remark);
            ra.addFlashAttribute("success", "评标信息已保存");
        } catch (BusinessException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/tenders/" + tenderId + "/bids";
    }
}
