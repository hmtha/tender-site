package com.example.tender.config;

import com.example.tender.domain.Bid;
import com.example.tender.domain.BidStatus;
import com.example.tender.domain.Role;
import com.example.tender.domain.Tender;
import com.example.tender.domain.TenderStatus;
import com.example.tender.domain.User;
import com.example.tender.repository.BidRepository;
import com.example.tender.repository.TenderRepository;
import com.example.tender.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 首次启动时写入演示数据（账号、招标公告、投标记录）。
 *
 * <p>仅当数据库中还没有任何用户时执行；通过 {@code app.seed-enabled=false} 可完全关闭。
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final TenderRepository tenderRepository;
    private final BidRepository bidRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties appProperties;

    public DataInitializer(UserRepository userRepository,
                           TenderRepository tenderRepository,
                           BidRepository bidRepository,
                           PasswordEncoder passwordEncoder,
                           AppProperties appProperties) {
        this.userRepository = userRepository;
        this.tenderRepository = tenderRepository;
        this.bidRepository = bidRepository;
        this.passwordEncoder = passwordEncoder;
        this.appProperties = appProperties;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!appProperties.isSeedEnabled()) {
            log.info("演示数据初始化已关闭（app.seed-enabled=false）");
            return;
        }
        if (userRepository.count() > 0) {
            log.info("数据库已有 {} 个用户，跳过演示数据初始化", userRepository.count());
            return;
        }

        User admin = user("admin", "admin123", "平台管理员", "招标采购中心", "admin@example.com", "010-88880000", Role.ADMIN);
        User bidder1 = user("huayu", "bidder123", "张伟", "华宇建设集团有限公司", "zhangwei@huayu.example.com", "13800000001", Role.BIDDER);
        User bidder2 = user("zhongke", "bidder123", "李娜", "中科智能系统有限公司", "lina@zhongke.example.com", "13800000002", Role.BIDDER);
        User bidder3 = user("hengxin", "bidder123", "王强", "恒信机电设备有限公司", "wangqiang@hengxin.example.com", "13800000003", Role.BIDDER);

        LocalDateTime now = LocalDateTime.now();

        // ---------- 1. 招标中：机房改造工程 ----------
        Tender t1 = tender("ZB-" + now.getYear() + "-0001", "市政务云平台机房改造工程",
                "工程", "北京市", "市政务服务管理局", "中招国际招标有限公司",
                "2860000.00", "50000.00", now.minusDays(3), now.plusDays(15), now.plusDays(16),
                TenderStatus.PUBLISHED, "对现有机房进行供配电、精密空调、消防及动环监控系统整体改造。",
                """
                        一、项目概况
                        本项目为市政务云平台机房改造工程，改造面积约 860 平方米，包含供配电系统、精密空调系统、
                        气体消防系统、动环监控系统及综合布线。

                        二、招标范围
                        1. 机房装饰装修与防静电地板工程；
                        2. 双路市电引入及 UPS 系统（2×200kVA）；
                        3. 精密空调 8 台及新风系统；
                        4. 七氟丙烷气体消防系统；
                        5. 动环监控与门禁系统集成。

                        三、投标人资格要求
                        1. 具有独立法人资格，注册资本不低于人民币 1000 万元；
                        2. 具备建筑机电安装工程专业承包二级及以上资质；
                        3. 近三年完成单项合同额 200 万元以上的机房工程业绩不少于 2 项；
                        4. 本项目不接受联合体投标。

                        四、投标与开标
                        投标文件须于投标截止时间前通过本平台在线提交，逾期不予受理。
                        开标采用线上方式进行，投标人可在线查看开标结果。
                        """,
                "刘工", "010-88880001");
        tenderRepository.save(t1);

        // ---------- 2. 招标中：智慧黑板采购 ----------
        Tender t2 = tender("ZB-" + now.getYear() + "-0002", "全市中小学智慧黑板采购项目",
                "货物", "北京市", "市教育局", "市政府采购中心",
                "5400000.00", "100000.00", now.minusDays(5), now.plusDays(10), now.plusDays(11),
                TenderStatus.PUBLISHED, "为全市 120 所中小学采购智慧黑板 360 套，含安装调试与三年质保。",
                """
                        一、采购内容
                        智慧互动黑板（86 英寸）360 套，含配套教学软件、无线投屏模块、安装辅材与调试服务。

                        二、技术要求
                        1. 显示尺寸不小于 86 英寸，分辨率 3840×2160；
                        2. 支持红外多点触控，同时触控点数不少于 20 点；
                        3. 内置安卓系统与 OPS 电脑模块（i5/16G/512G SSD）；
                        4. 提供三年原厂质保及上门服务，2 小时响应、24 小时到场。

                        三、商务要求
                        1. 投标人须为设备制造商或取得制造商针对本项目唯一授权的代理商；
                        2. 交货期不超过合同签订后 45 个日历日；
                        3. 付款方式：验收合格后支付 95%，质保期满支付 5%。

                        四、评标办法
                        采用综合评分法，技术分 50 分、商务分 20 分、价格分 30 分。
                        """,
                "陈老师", "010-88880002");
        tenderRepository.save(t2);

        // ---------- 3. 招标中：轨道勘察设计咨询 ----------
        Tender t3 = tender("ZB-" + now.getYear() + "-0003", "城市轨道交通 3 号线勘察设计咨询服务",
                "服务", "上海市", "市轨道交通建设指挥部", "华杰工程咨询有限公司",
                "12800000.00", "200000.00", now.minusDays(1), now.plusDays(25), now.plusDays(26),
                TenderStatus.PUBLISHED, "3 号线一期工程（约 18.6 公里、12 座车站）的勘察与设计咨询服务。",
                """
                        一、项目概况
                        城市轨道交通 3 号线一期工程线路长约 18.6 公里，设车站 12 座，均为地下线。

                        二、服务内容
                        1. 工程勘察（初勘、详勘）及测绘；
                        2. 总体设计、初步设计、施工图设计咨询；
                        3. 施工配合与竣工验收阶段技术服务。

                        三、投标人资格要求
                        1. 具备工程设计综合资质甲级；
                        2. 项目负责人须具有高级工程师职称及同类项目业绩；
                        3. 近五年承担过城市轨道交通勘察设计项目不少于 1 项。

                        四、服务期限
                        自合同签订之日起至工程竣工验收合格后 12 个月止。
                        """,
                "赵工", "021-66660001");
        tenderRepository.save(t3);

        // ---------- 4. 已截止待评标：医疗设备维保 ----------
        Tender t4 = tender("ZB-" + now.getYear() + "-0004", "区人民医院医疗设备维保服务采购",
                "服务", "北京市", "区人民医院", "中招国际招标有限公司",
                "960000.00", "20000.00", now.minusDays(30), now.minusDays(2), now.plusHours(6),
                TenderStatus.BIDDING_CLOSED, "全院 CT、MRI、DR 等大型医疗设备三年期维保服务。",
                """
                        一、服务范围
                        全院 2 台 CT、1 台 3.0T MRI、4 台 DR、12 台彩超的整机全保服务，含球管、探测器等易损件。

                        二、服务要求
                        1. 提供 7×24 小时报修热线，接到报修后 4 小时内到场；
                        2. 每年不少于 4 次预防性维护保养并出具报告；
                        3. 常用备件须常备库存，单次停机时间不超过 48 小时。

                        三、服务期限
                        三年，合同一年一签，年度考核合格后续签。
                        """,
                "孙主任", "010-88880003");
        tenderRepository.save(t4);

        // ---------- 5. 已定标：道路照明节能改造 ----------
        Tender t5 = tender("ZB-" + now.getYear() + "-0005", "市政道路照明节能改造工程",
                "工程", "广州市", "市城市管理和综合执法局", "广建招标代理有限公司",
                "3600000.00", "60000.00", now.minusDays(60), now.minusDays(25), now.minusDays(24),
                TenderStatus.AWARDED, "对 26 条市政道路共 4200 盏路灯进行 LED 节能改造及智能控制升级。",
                """
                        一、项目概况
                        对市区 26 条道路共 4200 盏高压钠灯实施 LED 节能改造，并同步建设单灯控制系统。

                        二、改造要求
                        1. 改造后节电率不低于 60%；
                        2. 照明质量满足《城市道路照明设计标准》CJJ45 要求；
                        3. 提供五年质保及免费运维。

                        三、实施周期
                        合同签订后 120 个日历日内完成全部改造并通过验收。
                        """,
                "周工", "020-83330001");
        tenderRepository.save(t5);
        t5.setAwardTime(now.minusDays(20));

        // ---------- 6. 草稿 ----------
        Tender t6 = tender("ZB-" + now.getYear() + "-0006", "档案数字化加工服务采购项目",
                "服务", "北京市", "市档案馆", "市政府采购中心",
                "1500000.00", "30000.00", null, now.plusDays(30), now.plusDays(31),
                TenderStatus.DRAFT, "馆藏纸质档案约 500 万页的扫描、著录与数据挂接服务。",
                "（草稿内容待完善）拟对馆藏纸质档案进行数字化加工，包括扫描、图像处理、OCR 识别、条目著录与系统挂接。",
                "吴老师", "010-88880004");
        tenderRepository.save(t6);

        // ---------- 投标记录 ----------
        // t4：2 家投标，等待评标
        bid(t4, bidder1, "942000.00", 1095, "张伟", "13800000001", BidStatus.SUBMITTED,
                "提供原厂授权工程师驻场服务，承诺 4 小时到场、48 小时内修复。", 88);
        bid(t4, bidder2, "958000.00", 1095, "李娜", "13800000002", BidStatus.SUBMITTED,
                "依托全国备件中心仓，提供远程预警监测平台，故障提前预警。", 85);

        // t5：3 家投标，已定标（华宇中标）
        Bid w1 = bid(t5, bidder1, "3380000.00", 120, "张伟", "13800000001", BidStatus.WON,
                "采用一线品牌 LED 灯具，节电率承诺 65%，五年免费质保。", 94);
        bid(t5, bidder2, "3490000.00", 110, "李娜", "13800000002", BidStatus.LOST,
                "智能单灯控制系统支持远程调光与故障定位。", 90);
        bid(t5, bidder3, "3520000.00", 120, "王强", "13800000003", BidStatus.LOST,
                "提供节能效益分享模式，前三年由我方承担运维。", 86);

        t5.setWinnerBidId(w1.getId());
        t5.setAwardNotice("""
                市政道路照明节能改造工程（项目编号：%s）于 %s 完成评标定标工作。
                经评标委员会综合评审，确定 %s 为中标供应商，中标金额为人民币 3,380,000.00 元。
                现予以公示，公示期 3 个工作日。各有关当事人对中标结果有异议的，
                可在公示期内以书面形式向招标人提出质疑。
                """.formatted(t5.getCode(), now.minusDays(20).toLocalDate(), w1.getSupplier().getDisplayName()));
        tenderRepository.save(t5);

        log.info("演示数据初始化完成：{} 个用户，{} 个招标项目，{} 条投标记录",
                userRepository.count(), tenderRepository.count(), bidRepository.count());
        log.info("管理员账号 admin/admin123；供应商账号 huayu、zhongke、hengxin，密码 bidder123");
    }

    // ------------------------------------------------------------------ 构造工具

    private User user(String username, String rawPassword, String realName, String companyName,
                      String email, String phone, Role role) {
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setRealName(realName);
        user.setCompanyName(companyName);
        user.setEmail(email);
        user.setPhone(phone);
        user.setRole(role);
        user.setEnabled(true);
        return userRepository.save(user);
    }

    private Tender tender(String code, String title, String category, String region, String purchaser,
                          String agency, String budget, String deposit, LocalDateTime publishTime,
                          LocalDateTime bidDeadline, LocalDateTime openTime, TenderStatus status,
                          String summary, String content, String contactPerson, String contactPhone) {
        Tender t = new Tender();
        t.setCode(code);
        t.setTitle(title);
        t.setCategory(category);
        t.setRegion(region);
        t.setPurchaser(purchaser);
        t.setAgency(agency);
        t.setBudget(new BigDecimal(budget));
        t.setDeposit(new BigDecimal(deposit));
        t.setPublishTime(publishTime);
        t.setBidDeadline(bidDeadline);
        t.setOpenTime(openTime);
        t.setStatus(status);
        t.setSummary(summary);
        t.setContent(content);
        t.setContactPerson(contactPerson);
        t.setContactPhone(contactPhone);
        t.setCreatedBy("admin");
        return t;
    }

    private Bid bid(Tender tender, User supplier, String amount, int durationDays, String contactPerson,
                    String contactPhone, BidStatus status, String techSpec, int score) {
        Bid bid = new Bid();
        bid.setTender(tender);
        bid.setSupplier(supplier);
        bid.setAmount(new BigDecimal(amount));
        bid.setDurationDays(durationDays);
        bid.setContactPerson(contactPerson);
        bid.setContactPhone(contactPhone);
        bid.setStatus(status);
        bid.setTechSpec(techSpec);
        bid.setScore(score);
        bid.setSubmittedAt(tender.getBidDeadline().minusDays(2));
        bid.setUpdatedAt(tender.getBidDeadline().minusDays(2));
        return bidRepository.save(bid);
    }
}
