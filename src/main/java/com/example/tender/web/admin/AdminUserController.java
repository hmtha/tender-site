package com.example.tender.web.admin;

import com.example.tender.service.BusinessException;
import com.example.tender.service.UserService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 后台：供应商账号管理。 */
@Controller
@RequestMapping("/admin/users")
public class AdminUserController {

    private final UserService userService;

    public AdminUserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String keyword,
                       @RequestParam(defaultValue = "0") int page,
                       Model model) {
        model.addAttribute("page", userService.search(keyword,
                PageRequest.of(Math.max(page, 0), 10, Sort.by(Sort.Direction.ASC, "id"))));
        model.addAttribute("keyword", keyword);
        return "admin/user-list";
    }

    @PostMapping("/{id}/toggle")
    public String toggle(@PathVariable Long id,
                         @RequestParam boolean enabled,
                         Authentication authentication,
                         RedirectAttributes ra) {
        try {
            userService.setEnabled(id, enabled, authentication.getName());
            ra.addFlashAttribute("success", enabled ? "账号已启用" : "账号已停用");
        } catch (BusinessException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/users";
    }

    @PostMapping("/{id}/reset-password")
    public String resetPassword(@PathVariable Long id,
                                @RequestParam String newPassword,
                                RedirectAttributes ra) {
        try {
            com.example.tender.domain.User user = userService.getById(id);
            userService.resetPassword(id, newPassword);
            ra.addFlashAttribute("success", "已重置 " + user.getUsername() + " 的密码");
        } catch (BusinessException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/users";
    }
}
