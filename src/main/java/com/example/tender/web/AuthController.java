package com.example.tender.web;

import com.example.tender.dto.RegisterForm;
import com.example.tender.service.BusinessException;
import com.example.tender.service.UserService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 登录页与供应商注册。 */
@Controller
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    /** 登录页；error / logout / registered / expired 由 Spring Security 跳转时携带。 */
    @GetMapping("/login")
    public String login() {
        return "auth/login";
    }

    @GetMapping("/register")
    public String registerForm(Model model) {
        if (!model.containsAttribute("registerForm")) {
            model.addAttribute("registerForm", new RegisterForm());
        }
        return "auth/register";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("registerForm") RegisterForm form,
                           BindingResult binding,
                           RedirectAttributes redirectAttributes) {
        if (binding.hasErrors()) {
            return "auth/register";
        }
        try {
            userService.register(form);
        } catch (BusinessException e) {
            binding.rejectValue("username", "duplicate", e.getMessage());
            return "auth/register";
        }
        redirectAttributes.addFlashAttribute("success", "注册成功，请使用新账号登录");
        return "redirect:/login?registered";
    }
}
