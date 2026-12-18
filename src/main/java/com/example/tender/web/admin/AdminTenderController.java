package com.example.tender.web.admin;

import com.example.tender.domain.Tender;
import com.example.tender.domain.TenderStatus;
import com.example.tender.dto.TenderForm;
import com.example.tender.dto.TenderQuery;
import com.example.tender.service.BidService;
import com.example.tender.service.BusinessException;
import com.example.tender.service.TenderService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;

/** 后台：招标项目管理、状态流转与定标。 */
@Controller
@RequestMapping("/admin/tenders")
public class AdminTenderController {

    private final TenderService tenderService;
    private final BidService bidService;

    public AdminTenderController(TenderService tenderService, BidService bidService) {
        this.tenderService = tenderService;
        this.bidService = bidService;
    }

    @GetMapping
    public String list(@ModelAttribute("query") TenderQuery query,
                       @RequestParam(defaultValue = "0") int page,
                       Model model) {
        query.setIncludeDrafts(true);
        model.addAttribute("page", tenderService.search(query,
                PageRequest.of(Math.max(page, 0), 10, Sort.by(Sort.Direction.DESC, "id"))));
        model.addAttribute("categories", tenderService.allCategories());
        model.addAttribute("regions", tenderService.allRegions());
        model.addAttribute("statuses", TenderStatus.values());
        return "admin/tender-list";
    }

    // ---------------------------------------------------------------- 新建

    @GetMapping("/new")
    public String createForm(Model model) {
        TenderForm form = new TenderForm();
        form.setBidDeadline(LocalDateTime.now().plusDays(20).withSecond(0).withNano(0));
        form.setOpenTime(form.getBidDeadline().plusHours(2));
        form.setPublishTime(LocalDateTime.now().withSecond(0).withNano(0));
        model.addAttribute("tenderForm", form);
        model.addAttribute("mode", "create");
        model.addAttribute("formAction", "/admin/tenders");
        return "admin/tender-form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("tenderForm") TenderForm form,
                         BindingResult binding,
                         Authentication authentication,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        if (binding.hasErrors()) {
            model.addAttribute("mode", "create");
            model.addAttribute("formAction", "/admin/tenders");
            return "admin/tender-form";
        }
        try {
            Tender tender = tenderService.save(form, authentication.getName(), form.getAttachment());
            redirectAttributes.addFlashAttribute("success",
                    "已保存为草稿：" + tender.getCode() + "（确认无误后点击“发布公告”）");
            return "redirect:/admin/tenders/" + tender.getId() + "/edit";
        } catch (BusinessException e) {
            binding.reject("business", e.getMessage());
            model.addAttribute("mode", "create");
            model.addAttribute("formAction", "/admin/tenders");
            return "admin/tender-form";
        }
    }

    // ---------------------------------------------------------------- 编辑

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        Tender tender = tenderService.getById(id);
        model.addAttribute("tenderForm", toForm(tender));
        model.addAttribute("mode", "edit");
        model.addAttribute("formAction", "/admin/tenders/" + id);
        model.addAttribute("tender", tender);
        model.addAttribute("bidCount", bidService.countByTender(id));
        return "admin/tender-form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id,
                         @Valid @ModelAttribute("tenderForm") TenderForm form,
                         BindingResult binding,
                         Authentication authentication,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        form.setId(id);
        if (binding.hasErrors()) {
            model.addAttribute("mode", "edit");
            model.addAttribute("formAction", "/admin/tenders/" + id);
            model.addAttribute("tender", tenderService.getById(id));
            return "admin/tender-form";
        }
        try {
            tenderService.save(form, authentication.getName(), form.getAttachment());
            redirectAttributes.addFlashAttribute("success", "招标项目已更新");
        } catch (BusinessException e) {
            binding.reject("business", e.getMessage());
            model.addAttribute("mode", "edit");
            model.addAttribute("formAction", "/admin/tenders/" + id);
            model.addAttribute("tender", tenderService.getById(id));
            return "admin/tender-form";
        }
        return "redirect:/admin/tenders/" + id + "/edit";
    }

    // ---------------------------------------------------------------- 状态流转

    @PostMapping("/{id}/publish")
    public String publish(@PathVariable Long id, RedirectAttributes ra) {
        return runAndRedirect(id, ra, "公告已发布，供应商现在可以投标", () -> tenderService.publish(id));
    }

    @PostMapping("/{id}/close")
    public String close(@PathVariable Long id, RedirectAttributes ra) {
        return runAndRedirect(id, ra, "已截止投标，可以进入评标", () -> tenderService.closeBidding(id));
    }

    @PostMapping("/{id}/evaluate")
    public String evaluate(@PathVariable Long id, RedirectAttributes ra) {
        return runAndRedirect(id, ra, "项目已进入评标阶段", () -> tenderService.startEvaluation(id));
    }

    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable Long id, RedirectAttributes ra) {
        return runAndRedirect(id, ra, "项目已取消，相关投标已作废", () -> tenderService.cancel(id));
    }

    private String runAndRedirect(Long id, RedirectAttributes ra, String successMessage, Runnable action) {
        try {
            action.run();
            ra.addFlashAttribute("success", successMessage);
        } catch (BusinessException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/tenders/" + id + "/edit";
    }

    // ---------------------------------------------------------------- 评标定标

    @GetMapping("/{id}/bids")
    public String bids(@PathVariable Long id, Model model) {
        Tender tender = tenderService.getById(id);
        model.addAttribute("tender", tender);
        model.addAttribute("bids", bidService.listByTender(id));
        model.addAttribute("lowestAmount", bidService.lowestActiveAmount(id));
        model.addAttribute("winner", bidService.findWinner(tender));
        return "admin/tender-bids";
    }

    @PostMapping("/{id}/award")
    public String award(@PathVariable Long id,
                        @RequestParam Long bidId,
                        @RequestParam(required = false) String awardNotice,
                        @RequestParam(required = false) Integer score,
                        @RequestParam(required = false) String remark,
                        RedirectAttributes ra) {
        try {
            tenderService.award(id, bidId, awardNotice, score, remark);
            ra.addFlashAttribute("success", "定标完成，中标公示已生成");
        } catch (BusinessException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/tenders/" + id + "/bids";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        try {
            tenderService.delete(id);
            ra.addFlashAttribute("success", "招标项目已删除");
        } catch (BusinessException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/tenders/" + id + "/edit";
        }
        return "redirect:/admin/tenders";
    }

    // ---------------------------------------------------------------- 工具

    private TenderForm toForm(Tender tender) {
        TenderForm form = new TenderForm();
        form.setId(tender.getId());
        form.setCode(tender.getCode());
        form.setTitle(tender.getTitle());
        form.setCategory(tender.getCategory());
        form.setRegion(tender.getRegion());
        form.setPurchaser(tender.getPurchaser());
        form.setAgency(tender.getAgency());
        form.setBudget(tender.getBudget());
        form.setDeposit(tender.getDeposit());
        form.setPublishTime(tender.getPublishTime());
        form.setBidDeadline(tender.getBidDeadline());
        form.setOpenTime(tender.getOpenTime());
        form.setSummary(tender.getSummary());
        form.setContent(tender.getContent());
        form.setContactPerson(tender.getContactPerson());
        form.setContactPhone(tender.getContactPhone());
        return form;
    }
}
