package com.example.tender.web;

import com.example.tender.domain.Bid;
import com.example.tender.domain.BidStatus;
import com.example.tender.domain.Tender;
import com.example.tender.domain.User;
import com.example.tender.dto.BidForm;
import com.example.tender.security.CurrentUser;
import com.example.tender.service.BidService;
import com.example.tender.service.BusinessException;
import com.example.tender.service.TenderService;
import com.example.tender.service.UserService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 供应商投标填报、我的投标、个人资料。 */
@Controller
public class BidController {

    private final TenderService tenderService;
    private final BidService bidService;
    private final UserService userService;

    public BidController(TenderService tenderService, BidService bidService, UserService userService) {
        this.tenderService = tenderService;
        this.bidService = bidService;
        this.userService = userService;
    }

    // ------------------------------------------------------------- 投标填报

    @GetMapping("/bid/new/{tenderId}")
    public String bidForm(@PathVariable Long tenderId,
                          @CurrentUser User currentUser,
                          Model model,
                          RedirectAttributes redirectAttributes) {
        Tender tender = tenderService.getPublicById(tenderId);
        if (!tender.isOpenForBid()) {
            redirectAttributes.addFlashAttribute("error", "该项目当前不接受投标（" + tender.getStatus().getLabel() + "）");
            return "redirect:/tenders/" + tenderId;
        }
        Bid existing = bidService.findByTenderAndSupplier(tenderId, currentUser);
        if (existing != null && existing.getStatus() != BidStatus.WITHDRAWN) {
            redirectAttributes.addFlashAttribute("error", "您已提交过该项目的投标，不能重复提交");
            return "redirect:/me/bids";
        }
        BidForm form = new BidForm();
        form.setContactPerson(currentUser.getRealName());
        form.setContactPhone(currentUser.getPhone());
        model.addAttribute("bidForm", form);
        model.addAttribute("tender", tender);
        model.addAttribute("existing", existing);
        return "bid/form";
    }

    @PostMapping("/bid/{tenderId}")
    public String submit(@PathVariable Long tenderId,
                         @Valid @ModelAttribute("bidForm") BidForm bidForm,
                         BindingResult binding,
                         @CurrentUser User currentUser,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        Tender tender = tenderService.getPublicById(tenderId);
        if (binding.hasErrors()) {
            model.addAttribute("tender", tender);
            return "bid/form";
        }
        try {
            bidService.submit(tenderId, bidForm, currentUser);
        } catch (BusinessException e) {
            binding.reject("business", e.getMessage());
            model.addAttribute("tender", tender);
            return "bid/form";
        }
        redirectAttributes.addFlashAttribute("success", "投标提交成功，可在“我的投标”中查看");
        return "redirect:/me/bids";
    }

    @GetMapping("/me/bids")
    public String myBids(@CurrentUser User currentUser, Model model) {
        model.addAttribute("bids", bidService.listBySupplier(currentUser.getId()));
        return "bid/my-bids";
    }

    @PostMapping("/me/bids/{id}/withdraw")
    public String withdraw(@PathVariable Long id,
                           @CurrentUser User currentUser,
                           RedirectAttributes redirectAttributes) {
        try {
            bidService.withdraw(id, currentUser);
            redirectAttributes.addFlashAttribute("success", "投标已撤回，可在截止时间前重新提交");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/me/bids";
    }

    // ------------------------------------------------------------- 个人资料

    @GetMapping("/me/profile")
    public String profile(@CurrentUser User currentUser) {
        return "me/profile";
    }

    @PostMapping("/me/profile")
    public String updateProfile(@CurrentUser User currentUser,
                                @RequestParam(required = false) String realName,
                                @RequestParam(required = false) String companyName,
                                @RequestParam(required = false) String email,
                                @RequestParam(required = false) String phone,
                                RedirectAttributes redirectAttributes) {
        try {
            userService.updateProfile(currentUser.getUsername(), realName, companyName, email, phone);
            redirectAttributes.addFlashAttribute("success", "资料已更新");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/me/profile";
    }

    @PostMapping("/me/password")
    public String changePassword(@CurrentUser User currentUser,
                                 @RequestParam String oldPassword,
                                 @RequestParam String newPassword,
                                 @RequestParam String confirmPassword,
                                 RedirectAttributes redirectAttributes) {
        try {
            userService.changePassword(currentUser.getUsername(), oldPassword, newPassword, confirmPassword);
            redirectAttributes.addFlashAttribute("success", "密码修改成功，下次登录请使用新密码");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/me/profile";
    }
}
