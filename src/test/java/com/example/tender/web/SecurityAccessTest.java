package com.example.tender.web;

import com.example.tender.domain.Bid;
import com.example.tender.domain.BidStatus;
import com.example.tender.domain.Role;
import com.example.tender.domain.Tender;
import com.example.tender.domain.User;
import com.example.tender.dto.BidForm;
import com.example.tender.dto.TenderForm;
import com.example.tender.repository.BidRepository;
import com.example.tender.repository.UserRepository;
import com.example.tender.service.BidService;
import com.example.tender.service.TenderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Web 层测试：页面渲染、访问控制、CSRF 防护。
 *
 * <p>其中的模板渲染断言同时也是模板语法回归测试（模板解析异常会直接让用例失败）。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityAccessTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TenderService tenderService;

    @Autowired
    private BidService bidService;

    @Autowired
    private BidRepository bidRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Tender publishedTender;

    @BeforeEach
    void setUp() {
        saveUser("sec_admin", Role.ADMIN);
        saveUser("sec_bidder", Role.BIDDER);

        TenderForm form = new TenderForm();
        form.setTitle("访问控制测试项目");
        form.setCategory("工程");
        form.setRegion("测试地区");
        form.setPurchaser("测试招标人");
        form.setBudget(new BigDecimal("100000.00"));
        form.setBidDeadline(LocalDateTime.now().plusDays(5));
        form.setOpenTime(LocalDateTime.now().plusDays(6));
        form.setSummary("用于 Web 层测试");
        form.setContent("正文");
        Tender tender = tenderService.save(form, "sec_admin", null);
        tenderService.publish(tender.getId());
        publishedTender = tenderService.getById(tender.getId());
    }

    @Test
    @DisplayName("公开页面无需登录即可访问并正常渲染")
    void publicPagesRenderForAnonymous() throws Exception {
        mockMvc.perform(get("/")).andExpect(status().isOk())
                .andExpect(content().string(containsString("公共资源招标采购平台")));
        mockMvc.perform(get("/tenders")).andExpect(status().isOk())
                .andExpect(content().string(containsString("招标公告")));
        mockMvc.perform(get("/awards")).andExpect(status().isOk());
        mockMvc.perform(get("/login")).andExpect(status().isOk())
                .andExpect(content().string(containsString("用户登录")));
        mockMvc.perform(get("/register")).andExpect(status().isOk())
                .andExpect(content().string(containsString("投标供应商注册")));
        mockMvc.perform(get("/tenders/" + publishedTender.getId())).andExpect(status().isOk())
                .andExpect(content().string(containsString("访问控制测试项目")));
    }

    @Test
    @DisplayName("未登录访问受保护资源跳转到登录页")
    void protectedResourcesRedirectAnonymousToLogin() throws Exception {
        mockMvc.perform(get("/admin")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
        mockMvc.perform(get("/admin/tenders")).andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/me/bids")).andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/me/profile")).andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/bid/new/" + publishedTender.getId())).andExpect(status().is3xxRedirection());
    }

    @Test
    @DisplayName("供应商访问后台返回 403")
    void bidderCannotAccessAdminArea() throws Exception {
        mockMvc.perform(get("/admin").with(user("sec_bidder").roles("BIDDER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/users").with(user("sec_bidder").roles("BIDDER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/tenders/new").with(user("sec_bidder").roles("BIDDER")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("管理员后台页面全部正常渲染")
    void adminPagesRender() throws Exception {
        mockMvc.perform(get("/admin").with(user("sec_admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("数据概览")));
        mockMvc.perform(get("/admin/tenders").with(user("sec_admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("招标项目管理")));
        mockMvc.perform(get("/admin/tenders/new").with(user("sec_admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("项目信息")));
        mockMvc.perform(get("/admin/users").with(user("sec_admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("账号列表")));
        mockMvc.perform(get("/admin/tenders/" + publishedTender.getId() + "/edit")
                        .with(user("sec_admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("发布公告")));
        mockMvc.perform(get("/admin/tenders/" + publishedTender.getId() + "/bids")
                        .with(user("sec_admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("投标一览")));
    }

    @Test
    @DisplayName("供应商页面正常渲染")
    void bidderPagesRender() throws Exception {
        mockMvc.perform(get("/me/bids").with(user("sec_bidder").roles("BIDDER")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/me/profile").with(user("sec_bidder").roles("BIDDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("企业资料")));
        mockMvc.perform(get("/bid/new/" + publishedTender.getId()).with(user("sec_bidder").roles("BIDDER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("投标信息填报")));
    }

    @Test
    @DisplayName("已登录用户缺少 CSRF token 的 POST 被拒绝")
    void postWithoutCsrfIsForbidden() throws Exception {
        mockMvc.perform(post("/admin/tenders").with(user("sec_admin").roles("ADMIN"))
                        .param("title", "无 CSRF 的提交")
                        .param("category", "服务")
                        .param("purchaser", "测试")
                        .param("bidDeadline", "2030-01-01T10:00"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("带 CSRF token 的合法提交可以创建项目并跳转")
    void postWithCsrfSucceeds() throws Exception {
        mockMvc.perform(post("/admin/tenders").with(user("sec_admin").roles("ADMIN")).with(csrf())
                        .param("title", "MockMvc 创建的项目")
                        .param("category", "服务")
                        .param("purchaser", "测试招标人")
                        .param("bidDeadline", LocalDateTime.now().plusDays(8).toString())
                        .param("openTime", LocalDateTime.now().plusDays(9).toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/admin/tenders/*/edit"));
    }

    @Test
    @DisplayName("缺少必填项时回显表单并给出错误提示")
    void validationErrorsAreRendered() throws Exception {
        mockMvc.perform(post("/admin/tenders").with(user("sec_admin").roles("ADMIN")).with(csrf())
                        .param("title", "")
                        .param("category", "服务")
                        .param("purchaser", "")
                        .param("bidDeadline", LocalDateTime.now().plusDays(8).toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("项目名称不能为空")))
                .andExpect(content().string(containsString("招标人不能为空")));
    }

    @Test
    @DisplayName("撤回投标必须使用登录用户，不能被 URL 路径变量覆盖（批量赋值回归）")
    void withdrawUsesAuthenticatedUserNotPathVariable() throws Exception {
        User bidder = userRepository.findByUsername("sec_bidder").orElseThrow();

        BidForm form = new BidForm();
        form.setAmount(new BigDecimal("88000.00"));
        form.setDurationDays(15);
        form.setContactPerson("投标联系人");
        form.setTechSpec("方案");
        Bid bid = bidService.submit(publishedTender.getId(), form, bidder);

        // 路径变量值刻意与登录用户 ID 不同：历史上它会被绑定到 currentUser.id，
        // 导致撤回时查不到自己的投标。
        mockMvc.perform(post("/me/bids/" + bid.getId() + "/withdraw")
                        .with(user("sec_bidder").roles("BIDDER")).with(csrf()))
                .andExpect(status().is3xxRedirection());

        assertThat(bidRepository.findById(bid.getId()).orElseThrow().getStatus())
                .isEqualTo(BidStatus.WITHDRAWN);
    }

    @Test
    @DisplayName("个人资料接口忽略 role/enabled 等越权参数")
    void profileUpdateIgnoresPrivilegeParameters() throws Exception {
        mockMvc.perform(post("/me/profile")
                        .with(user("sec_bidder").roles("BIDDER")).with(csrf())
                        .param("realName", "改名后的联系人")
                        .param("companyName", "改名后的公司")
                        .param("role", "ADMIN")
                        .param("enabled", "false")
                        .param("id", "1"))
                .andExpect(status().is3xxRedirection());

        User reloaded = userRepository.findByUsername("sec_bidder").orElseThrow();
        assertThat(reloaded.getRole()).isEqualTo(Role.BIDDER);
        assertThat(reloaded.isEnabled()).isTrue();
        assertThat(reloaded.getRealName()).isEqualTo("改名后的联系人");
        assertThat(reloaded.getCompanyName()).isEqualTo("改名后的公司");
    }

    @Test
    @DisplayName("不存在的静态资源返回 404")
    void unknownStaticResourceReturns404() throws Exception {
        mockMvc.perform(get("/css/no-such-file.css")).andExpect(status().isNotFound());
    }

    private void saveUser(String username, Role role) {
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode("test123456"));
        user.setRealName(username);
        user.setCompanyName(username + "公司");
        user.setRole(role);
        user.setEnabled(true);
        userRepository.save(user);
    }
}
