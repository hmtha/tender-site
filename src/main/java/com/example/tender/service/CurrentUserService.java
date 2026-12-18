package com.example.tender.service;

import com.example.tender.domain.User;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

/** 把 Spring Security 的 {@link Authentication} 转换为业务用户实体。 */
@Service
public class CurrentUserService {

    private final UserService userService;

    public CurrentUserService(UserService userService) {
        this.userService = userService;
    }

    /** 未登录（匿名）时返回 {@code null}。 */
    public User get(Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return userService.findByUsername(authentication.getName()).orElse(null);
    }

    /** 要求必须已登录，否则抛业务异常。 */
    public User require(Authentication authentication) {
        User user = get(authentication);
        if (user == null) {
            throw new BusinessException("登录状态已失效，请重新登录");
        }
        return user;
    }
}
