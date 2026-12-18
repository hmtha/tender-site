package com.example.tender.repository;

import com.example.tender.domain.Bid;
import com.example.tender.domain.BidStatus;
import com.example.tender.domain.Tender;
import com.example.tender.domain.TenderStatus;
import com.example.tender.domain.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 投标仓储层测试。
 *
 * <p>重点回归：按 (投标ID, 供应商ID) 查询必须使用正确的供应商，历史上出现过
 * 派生查询把投标 ID 同时绑定到 supplier_id 的缺陷，导致投标人无法撤回自己的投标。
 */
@DataJpaTest
@ActiveProfiles("test")
class BidRepositoryTest {

    @Autowired
    private BidRepository bidRepository;

    @Autowired
    private TenderRepository tenderRepository;

    @Autowired
    private UserRepository userRepository;

    private Tender tender;
    private User alice;
    private User bob;
    private Bid aliceBid;

    @BeforeEach
    void setUp() {
        tender = new Tender();
        tender.setCode("ZB-TEST-0001");
        tender.setTitle("仓储层测试项目");
        tender.setCategory("服务");
        tender.setPurchaser("测试招标人");
        tender.setBidDeadline(LocalDateTime.now().plusDays(10));
        tender.setStatus(TenderStatus.PUBLISHED);
        tender = tenderRepository.save(tender);

        alice = userRepository.save(user("alice", "爱丽丝公司"));
        bob = userRepository.save(user("bob", "鲍勃公司"));

        aliceBid = bidRepository.save(bid(tender, alice, "100000.00"));
    }

    @Test
    @DisplayName("findOwnedBid：本人可以查到自己的投标")
    void findOwnedBidReturnsBidForOwner() {
        assertThat(bidRepository.findOwnedBid(aliceBid.getId(), alice.getId()))
                .isPresent()
                .get()
                .extracting(Bid::getId)
                .isEqualTo(aliceBid.getId());
    }

    @Test
    @DisplayName("findOwnedBid：他人无法查到不属于自己的投标（越权防护）")
    void findOwnedBidReturnsEmptyForOtherSupplier() {
        assertThat(bidRepository.findOwnedBid(aliceBid.getId(), bob.getId())).isEmpty();
    }

    @Test
    @DisplayName("findOneByTenderIdAndSupplierId：按项目+供应商精确定位")
    void findOneByTenderAndSupplier() {
        assertThat(bidRepository.findOneByTenderIdAndSupplierId(tender.getId(), alice.getId())).isPresent();
        assertThat(bidRepository.findOneByTenderIdAndSupplierId(tender.getId(), bob.getId())).isEmpty();
    }

    @Test
    @DisplayName("同一供应商对同一项目不能重复投标（唯一约束生效）")
    void uniqueConstraintRejectsDuplicateBid() {
        Bid duplicate = bid(tender, alice, "99000.00");
        assertThatThrownBy(() -> bidRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("最低有效报价只统计已提交状态的投标")
    void lowestActiveAmountIgnoresWithdrawnBids() {
        assertThat(bidRepository.findLowestActiveAmount(tender.getId()))
                .isEqualByComparingTo(new BigDecimal("100000.00"));

        Bid bobBid = bidRepository.save(bid(tender, bob, "88000.00"));
        assertThat(bidRepository.findLowestActiveAmount(tender.getId()))
                .isEqualByComparingTo(new BigDecimal("88000.00"));

        bobBid.setStatus(BidStatus.WITHDRAWN);
        bidRepository.saveAndFlush(bobBid);
        assertThat(bidRepository.findLowestActiveAmount(tender.getId()))
                .isEqualByComparingTo(new BigDecimal("100000.00"));
    }

    @Test
    @DisplayName("按项目查询投标按报价升序排列")
    void bidsOrderedByAmount() {
        bidRepository.save(bid(tender, bob, "88000.00"));
        assertThat(bidRepository.findByTenderIdOrderByAmountAsc(tender.getId()))
                .extracting(Bid::getAmount)
                .containsExactly(new BigDecimal("88000.00"), new BigDecimal("100000.00"));
    }

    private User user(String username, String company) {
        User u = new User();
        u.setUsername(username);
        u.setPassword("$2a$10$abcdefghijklmnopqrstuv");
        u.setRealName(username);
        u.setCompanyName(company);
        u.setRole(com.example.tender.domain.Role.BIDDER);
        u.setEnabled(true);
        return u;
    }

    private Bid bid(Tender tender, User supplier, String amount) {
        Bid b = new Bid();
        b.setTender(tender);
        b.setSupplier(supplier);
        b.setAmount(new BigDecimal(amount));
        b.setStatus(BidStatus.SUBMITTED);
        b.setContactPerson(supplier.getRealName());
        return b;
    }
}
