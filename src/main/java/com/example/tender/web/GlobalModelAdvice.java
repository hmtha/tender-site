package com.example.tender.web;

import com.example.tender.domain.User;
import com.example.tender.service.CurrentUserService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * 为所有页面注入公共模型属性。
 *
 * <p>{@code currentUser} 只用于模板渲染；控制器方法请使用
 * {@link com.example.tender.security.CurrentUser @CurrentUser} 注解获取登录用户实体，
 * 切勿用 {@code @ModelAttribute("currentUser")} 接收实体参数（会被路径变量/表单参数批量赋值）。
 */
@ControllerAdvice
public class GlobalModelAdvice {

    private final CurrentUserService currentUserService;

    public GlobalModelAdvice(CurrentUserService currentUserService) {
        this.currentUserService = currentUserService;
    }

    @ModelAttribute("currentUser")
    public User currentUser(Authentication authentication) {
        return currentUserService.get(authentication);
    }

    @ModelAttribute("ctx")
    public String contextPath(HttpServletRequest request) {
        return request.getContextPath();
    }

    /** 当前请求路径，用于导航高亮。 */
    @ModelAttribute("currentPath")
    public String currentPath(HttpServletRequest request) {
        return request.getRequestURI();
    }

    @ModelAttribute("currentYear")
    public int currentYear() {
        return java.time.LocalDate.now().getYear();
    }
}
