package com.example.tender.service;

import com.example.tender.domain.Bid;
import com.example.tender.domain.BidStatus;
import com.example.tender.domain.Role;
import com.example.tender.domain.Tender;
import com.example.tender.domain.TenderStatus;
import com.example.tender.domain.User;
import com.example.tender.dto.BidForm;
import com.example.tender.dto.TenderForm;
import com.example.tender.repository.BidRepository;
import com.example.tender.repository.TenderRepository;
import com.example.tender.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 招标全流程业务规则测试：发布 → 投标 → 撤回 → 截止 → 评标 → 定标。 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class TenderWorkflowTest {

    @Autowired
    private TenderService tenderService;

    @Autowired
    private BidService bidService;

    @Autowired
    private UserService userService;

    @Autowired
    private TenderRepository tenderRepository;

    @Autowired
    private BidRepository bidRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User admin;
    private User supplierA;
    private User supplierB;

    @BeforeEach
    void setUp() {
        admin = userRepository.save(user("wf_admin", Role.ADMIN));
        supplierA = userRepository.save(user("wf_supplier_a", Role.BIDDER));
        supplierB = userRepository.save(user("wf_supplier_b", Role.BIDDER));
    }

    @Test
    @DisplayName("完整流程：草稿 → 发布 → 投标 → 截止 → 评标 → 定标")
    void fullTenderWorkflow() {
        Tender tender = tenderService.save(newTenderForm("全流程测试项目"), admin.getUsername(), null);
        assertThat(tender.getStatus()).isEqualTo(TenderStatus.DRAFT);
        assertThat(tender.getCode()).startsWith("ZB-");
        assertThat(tender.getStatus().isPublicVisible()).isFalse();

        tenderService.publish(tender.getId());
        Tender published = tenderService.getById(tender.getId());
        assertThat(published.getStatus()).isEqualTo(TenderStatus.PUBLISHED);
        assertThat(published.isOpenForBid()).isTrue();

        Bid bidA = bidService.submit(tender.getId(), bidForm("120000.00", "甲方方案"), supplierA);
        Bid bidB = bidService.submit(tender.getId(), bidForm("118000.00", "乙方方案"), supplierB);
        assertThat(bidA.getStatus()).isEqualTo(BidStatus.SUBMITTED);
        assertThat(bidService.countActiveByTender(tender.getId())).isEqualTo(2);
        assertThat(bidService.lowestActiveAmount(tender.getId()))
                .isEqualByComparingTo(new BigDecimal("118000.00"));

        // 重复投标被拒绝
        assertThatThrownBy(() -> bidService.submit(tender.getId(), bidForm("110000.00", "x"), supplierA))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("不能重复提交");

        // 撤回后再投标
        bidService.withdraw(bidA.getId(), supplierA);
        assertThat(bidRepository.findById(bidA.getId()).orElseThrow().getStatus())
                .isEqualTo(BidStatus.WITHDRAWN);
        assertThat(bidService.countActiveByTender(tender.getId())).isEqualTo(1);

        Bid resubmitted = bidService.submit(tender.getId(), bidForm("115000.00", "甲方改进方案"), supplierA);
        assertThat(resubmitted.getId()).isEqualTo(bidA.getId());
        assertThat(resubmitted.getStatus()).isEqualTo(BidStatus.SUBMITTED);

        // 越权撤回：B 不能撤回 A 的投标
        assertThatThrownBy(() -> bidService.withdraw(resubmitted.getId(), supplierB))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("不属于当前账号");

        // 关闭投标 → 评标 → 定标
        tenderService.closeBidding(tender.getId());
        assertThat(tenderService.getById(tender.getId()).isOpenForBid()).isFalse();

        tenderService.startEvaluation(tender.getId());
        assertThat(tenderService.getById(tender.getId()).getStatus()).isEqualTo(TenderStatus.EVALUATING);

        tenderService.award(tender.getId(), bidB.getId(), null, 95, "技术方案最优");
        Tender awarded = tenderService.getById(tender.getId());
        assertThat(awarded.getStatus()).isEqualTo(TenderStatus.AWARDED);
        assertThat(awarded.getWinnerBidId()).isEqualTo(bidB.getId());
        assertThat(awarded.getAwardNotice()).contains("中标供应商").contains("118000.00");

        assertThat(bidRepository.findById(bidB.getId()).orElseThrow().getStatus()).isEqualTo(BidStatus.WON);
        assertThat(bidRepository.findById(bidB.getId()).orElseThrow().getScore()).isEqualTo(95);
        assertThat(bidRepository.findById(resubmitted.getId()).orElseThrow().getStatus()).isEqualTo(BidStatus.LOST);

        // 已定标项目不可再修改、不可重复定标
        assertThatThrownBy(() -> tenderService.save(editForm(awarded), admin.getUsername(), null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("已定标项目不可再修改");
        assertThatThrownBy(() -> tenderService.award(tender.getId(), bidB.getId(), null, null, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("已完成定标");
    }

    @Test
    @DisplayName("超过投标截止时间的项目不能投标，也不能撤回")
    void biddingClosedAfterDeadline() {
        TenderForm form = newTenderForm("已过期项目");
        form.setBidDeadline(LocalDateTime.now().plusDays(3));
        Tender tender = tenderService.save(form, admin.getUsername(), null);
        tenderService.publish(tender.getId());

        Bid bid = bidService.submit(tender.getId(), bidForm("50000.00", "方案"), supplierA);

        // 人为把截止时间调到过去，并触发定时任务的状态翻转
        Tender stored = tenderService.getById(tender.getId());
        stored.setBidDeadline(LocalDateTime.now().minusMinutes(1));
        tenderRepository.saveAndFlush(stored);

        assertThatThrownBy(() -> bidService.submit(tender.getId(), bidForm("49000.00", "方案"), supplierB))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("不在投标期内");
        assertThatThrownBy(() -> bidService.withdraw(bid.getId(), supplierA))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("无法撤回");

        int closed = tenderService.closeExpiredTenders();
        assertThat(closed).isGreaterThanOrEqualTo(1);
        assertThat(tenderService.getById(tender.getId()).getStatus()).isEqualTo(TenderStatus.BIDDING_CLOSED);
    }

    @Test
    @DisplayName("取消项目后所有有效投标作废")
    void cancelTenderInvalidatesBids() {
        Tender tender = tenderService.save(newTenderForm("待取消项目"), admin.getUsername(), null);
        tenderService.publish(tender.getId());
        Bid bid = bidService.submit(tender.getId(), bidForm("60000.00", "方案"), supplierA);

        tenderService.cancel(tender.getId());

        assertThat(tenderService.getById(tender.getId()).getStatus()).isEqualTo(TenderStatus.CANCELLED);
        assertThat(bidRepository.findById(bid.getId()).orElseThrow().getStatus()).isEqualTo(BidStatus.LOST);
        assertThat(tenderService.getPublicById(tender.getId()).getStatus()).isEqualTo(TenderStatus.CANCELLED);
    }

    @Test
    @DisplayName("已有投标记录的项目不能删除，只能取消")
    void cannotDeleteTenderWithBids() {
        Tender tender = tenderService.save(newTenderForm("待删除项目"), admin.getUsername(), null);
        tenderService.publish(tender.getId());
        bidService.submit(tender.getId(), bidForm("70000.00", "方案"), supplierA);

        assertThatThrownBy(() -> tenderService.delete(tender.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("不能删除");
    }

    @Test
    @DisplayName("草稿项目不对外公开")
    void draftTenderIsNotPublic() {
        Tender tender = tenderService.save(newTenderForm("草稿项目"), admin.getUsername(), null);
        assertThatThrownBy(() -> tenderService.getPublicById(tender.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("尚未发布");
    }

    @Test
    @DisplayName("项目编号重复时拒绝保存")
    void duplicateCodeRejected() {
        TenderForm first = newTenderForm("编号项目一");
        first.setCode("ZB-DUP-0001");
        tenderService.save(first, admin.getUsername(), null);

        TenderForm second = newTenderForm("编号项目二");
        second.setCode("ZB-DUP-0001");
        assertThatThrownBy(() -> tenderService.save(second, admin.getUsername(), null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("已存在");
    }

    @Test
    @DisplayName("用户注册：密码加密存储，账号重复与密码不一致被拒绝")
    void registerValidatesAndEncryptsPassword() {
        com.example.tender.dto.RegisterForm form = new com.example.tender.dto.RegisterForm();
        form.setUsername("newbidder01");
        form.setPassword("secret123");
        form.setConfirmPassword("secret123");
        form.setRealName("新供应商");
        form.setCompanyName("新供应商有限公司");

        User created = userService.register(form);

        assertThat(created.getRole()).isEqualTo(Role.BIDDER);
        assertThat(created.isEnabled()).isTrue();
        assertThat(created.getPassword()).isNotEqualTo("secret123");
        assertThat(passwordEncoder.matches("secret123", created.getPassword())).isTrue();

        assertThatThrownBy(() -> userService.register(form))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("已被注册");

        assertThatThrownBy(() -> userService.changePassword("newbidder01", "wrong", "newpass123", "newpass123"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("原密码不正确");
    }

    // ------------------------------------------------------------------ 构造工具

    private User user(String username, Role role) {
        User u = new User();
        u.setUsername(username);
        u.setPassword(passwordEncoder.encode("test123456"));
        u.setRealName(username);
        u.setCompanyName(username + "公司");
        u.setRole(role);
        u.setEnabled(true);
        return u;
    }

    private TenderForm newTenderForm(String title) {
        TenderForm form = new TenderForm();
        form.setTitle(title);
        form.setCategory("服务");
        form.setRegion("测试地区");
        form.setPurchaser("测试招标人");
        form.setAgency("测试代理机构");
        form.setBudget(new BigDecimal("200000.00"));
        form.setDeposit(new BigDecimal("5000.00"));
        form.setPublishTime(LocalDateTime.now());
        form.setBidDeadline(LocalDateTime.now().plusDays(10));
        form.setOpenTime(LocalDateTime.now().plusDays(11));
        form.setSummary("流程测试用项目");
        form.setContent("流程测试正文内容");
        form.setContactPerson("测试联系人");
        form.setContactPhone("010-12345678");
        return form;
    }

    private TenderForm editForm(Tender tender) {
        TenderForm form = newTenderForm("试图修改已定标项目");
        form.setId(tender.getId());
        form.setCode(tender.getCode());
        return form;
    }

    private BidForm bidForm(String amount, String techSpec) {
        BidForm form = new BidForm();
        form.setAmount(new BigDecimal(amount));
        form.setDurationDays(30);
        form.setContactPerson("投标联系人");
        form.setContactPhone("13900000000");
        form.setTechSpec(techSpec);
        return form;
    }
}
