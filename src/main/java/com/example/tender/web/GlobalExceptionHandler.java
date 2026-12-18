package com.example.tender.web;

import com.example.tender.service.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 统一异常处理。
 *
 * <p>业务异常回跳到来源页面并给出提示；其余异常交由 Spring Boot 的
 * {@code error/4xx.html}、{@code error/5xx.html} 模板渲染。
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public String handleBusiness(BusinessException ex, HttpServletRequest request, RedirectAttributes ra) {
        log.warn("业务校验失败: {}", ex.getMessage());
        ra.addFlashAttribute("error", ex.getMessage());
        return "redirect:" + safeReferer(request);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String handleUploadTooLarge(MaxUploadSizeExceededException ex,
                                       HttpServletRequest request,
                                       RedirectAttributes ra) {
        ra.addFlashAttribute("error", "上传文件过大，请压缩后重试（单文件上限 20MB）");
        return "redirect:" + safeReferer(request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public String handleAccessDenied(AccessDeniedException ex) {
        return "error/403";
    }

    /** 只允许跳回本站相对路径，避免开放重定向。 */
    private String safeReferer(HttpServletRequest request) {
        String referer = request.getHeader("Referer");
        if (referer == null || referer.isBlank()) {
            return "/";
        }
        int schemeIdx = referer.indexOf("://");
        if (schemeIdx < 0) {
            return referer.startsWith("/") ? referer : "/";
        }
        int pathIdx = referer.indexOf('/', schemeIdx + 3);
        if (pathIdx < 0) {
            return "/";
        }
        String host = referer.substring(0, pathIdx);
        String requestHost = request.getScheme() + "://" + request.getHeader("Host");
        if (!host.equalsIgnoreCase(requestHost)) {
            return "/";
        }
        return referer.substring(pathIdx);
    }
}
