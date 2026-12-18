package com.example.tender.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 注入当前登录用户实体。
 *
 * <p><b>为什么不用 {@code @ModelAttribute("currentUser")}：</b>
 * Spring MVC 的 {@code ExtendedServletRequestDataBinder} 会把 <b>URL 路径变量</b>
 * 也当作可绑定属性写入 {@code @ModelAttribute} 参数对象。若把 JPA 实体直接暴露为
 * {@code @ModelAttribute} 参数，形如 {@code POST /me/bids/6/withdraw} 的请求就会把
 * {@code currentUser.id} 覆盖成 6，并且攻击者还可以通过表单参数篡改
 * {@code role}、{@code enabled}、{@code password} 等字段（批量赋值 / mass assignment 漏洞）。
 *
 * <p>因此当前登录用户统一通过本注解 + {@link CurrentUserArgumentResolver} 注入，
 * 该解析器只从安全上下文中读取用户，绝不接受任何请求数据。
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface CurrentUser {

    /** 为 true 时要求必须已登录，否则抛出业务异常。 */
    boolean required() default true;
}
