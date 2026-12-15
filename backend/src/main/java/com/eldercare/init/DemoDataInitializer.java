package com.eldercare.init;

import com.eldercare.common.util.WatermarkUtil;
import com.eldercare.module.auth.entity.*;
import com.eldercare.module.auth.mapper.*;
import com.eldercare.module.elder.entity.ElderProfile;
import com.eldercare.module.elder.entity.FamilyElderBind;
import com.eldercare.module.elder.entity.VolunteerProfile;
import com.eldercare.module.elder.mapper.ElderProfileMapper;
import com.eldercare.module.elder.mapper.FamilyElderBindMapper;
import com.eldercare.module.elder.mapper.VolunteerProfileMapper;
import com.eldercare.module.order.entity.*;
import com.eldercare.module.order.mapper.*;
import com.eldercare.module.system.entity.CommunityBuilding;
import com.eldercare.module.system.entity.CommunityGrid;
import com.eldercare.module.system.entity.SensitiveAuditLog;
import com.eldercare.module.system.entity.SysConfig;
import com.eldercare.module.system.mapper.CommunityBuildingMapper;
import com.eldercare.module.system.mapper.CommunityGridMapper;
import com.eldercare.module.system.mapper.SensitiveAuditLogMapper;
import com.eldercare.module.system.mapper.SysConfigMapper;
import com.eldercare.module.timebank.entity.MallExchangeOrder;
import com.eldercare.module.timebank.entity.MallItem;
import com.eldercare.module.timebank.entity.TimeBankAccount;
import com.eldercare.module.timebank.entity.TimeBankLedger;
import com.eldercare.module.timebank.mapper.MallExchangeOrderMapper;
import com.eldercare.module.timebank.mapper.MallItemMapper;
import com.eldercare.module.timebank.mapper.TimeBankAccountMapper;
import com.eldercare.module.timebank.mapper.TimeBankLedgerMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.List;

/**
 * 离线答辩演示数据集自动初始化器（NFR-05）
 * 空库启动时幂等生成：5 类演示账号、4 网格 12 楼栋、105 老人、22 志愿者、126 条 6 个月工单、
 * 账务 100% 平衡的流水记录、8 款爱心驿站物资以及本地真实水印现场示例图
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DemoDataInitializer implements CommandLineRunner {

    @Value("${app.seed.enabled:true}")
    private boolean seedEnabled;

    @Value("${app.upload.base-dir:./uploads}")
    private String uploadBaseDir;

    private final SysRoleMapper roleMapper;
    private final SysPermissionMapper permMapper;
    private final SysRolePermissionMapper rolePermMapper;
    private final SysUserMapper userMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final CommunityGridMapper gridMapper;
    private final CommunityBuildingMapper buildingMapper;
    private final SysConfigMapper configMapper;
    private final ServiceCategoryMapper categoryMapper;
    private final ElderProfileMapper elderMapper;
    private final FamilyElderBindMapper familyBindMapper;
    private final VolunteerProfileMapper volunteerMapper;
    private final TimeBankAccountMapper accountMapper;
    private final TimeBankLedgerMapper ledgerMapper;
    private final ServiceOrderMapper orderMapper;
    private final OrderFulfillmentLogMapper fulfillmentLogMapper;
    private final OrderEvaluationMapper evalMapper;
    private final OrderAnomalyReviewMapper reviewMapper;
    private final MallItemMapper mallItemMapper;
    private final MallExchangeOrderMapper exchangeMapper;
    private final SensitiveAuditLogMapper auditLogMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void run(String... args) {
        if (!seedEnabled) return;
        if (roleMapper.selectCount(null) > 0) {
            log.info("[Seed] 数据库已初始化，跳过演示种子数据写入。");
            return;
        }
        log.info("[Seed] 检测到空库，开始初始化智慧社区居家养老互助演示数据集...");
        Random rng = new Random(20261214L);
        String defaultPwd = passwordEncoder.encode("123456");

        // 1. 角色与权限
        Map<String, Long> roleIds = initRolesAndPerms();

        // 2. 系统动态参数 12 条
        initSysConfigs();

        // 3. 社区网格 (4) 与楼栋 (12)
        List<CommunityGrid> grids = initGrids();
        List<CommunityBuilding> buildings = initBuildings(grids);

        // 4. 助老服务类目 (6)
        List<ServiceCategory> categories = initCategories();

        // 5. 核心演示账号（密码均为 123456）
        SysUser admin = createUser("admin", defaultPwd, "陈淑芬(居委会主任)", "13800000001", grids.get(0).getId(), 0,
                List.of(roleIds.get("ROLE_ADMIN")));
        SysUser grid01 = createUser("grid01", defaultPwd, "刘志强(第一网格员)", "13800000002", grids.get(0).getId(), 0,
                List.of(roleIds.get("ROLE_GRID_WORKER")));
        SysUser grid02 = createUser("grid02", defaultPwd, "黄丽华(第二网格员)", "13800000003", grids.get(1).getId(), 0,
                List.of(roleIds.get("ROLE_GRID_WORKER")));
        // 复合身份账号：子女 + 志愿者
        SysUser zhangFamily = createUser("zhang_family", defaultPwd, "张伟(子女兼志愿者)", "13800000004", grids.get(0).getId(), 0,
                List.of(roleIds.get("ROLE_FAMILY"), roleIds.get("ROLE_VOLUNTEER")));
        SysUser vol01 = createUser("vol01", defaultPwd, "林晓梅(五星志愿者)", "13800000005", grids.get(0).getId(), 0,
                List.of(roleIds.get("ROLE_VOLUNTEER")));
        SysUser elder01User = createUser("elder01", defaultPwd, "王桂兰", "13800000006", grids.get(0).getId(), 1,
                List.of(roleIds.get("ROLE_ELDER")));

        // 6. 22 名志愿者画像与账户（含 zhang_family 与 vol01 + 20 名社区志愿者）
        List<SysUser> volunteers = new ArrayList<>();
        volunteers.add(vol01);
        volunteers.add(zhangFamily);
        createVolunteerProfileAndAccount(vol01, grids.get(0), "[\"MEDICAL_ESCORT\",\"COMPANION\",\"HOUSEKEEPING\"]", 4.96, 26);
        createVolunteerProfileAndAccount(zhangFamily, grids.get(0), "[\"REPAIR\",\"MEDICAL_ESCORT\",\"SHOPPING\"]", 4.92, 18);

        String[] volNames = {
                "陈嘉豪", "李思琪", "周明远", "吴雅婷", "郑文博", "许小燕", "孙浩然", "胡静怡",
                "朱凯文", "徐美玲", "何俊杰", "郭欣怡", "高明辉", "梁晓彤", "谢志伟", "宋佳妮",
                "唐宇航", "韩雪梅", "冯子轩", "邓海燕"
        };
        String[] skillSets = {
                "[\"MEDICAL_ESCORT\",\"COMPANION\"]",
                "[\"HOUSEKEEPING\",\"MEAL_DELIVERY\"]",
                "[\"REPAIR\",\"SHOPPING\"]",
                "[\"COMPANION\",\"SHOPPING\"]",
                "[\"MEDICAL_ESCORT\",\"HOUSEKEEPING\"]"
        };
        for (int i = 0; i < volNames.length; i++) {
            CommunityGrid g = grids.get(i % grids.size());
            SysUser v = createUser("vol" + String.format("%02d", i + 2), defaultPwd, volNames[i],
                    "1391000" + String.format("%04d", i + 1), g.getId(), 0, List.of(roleIds.get("ROLE_VOLUNTEER")));
            volunteers.add(v);
            double rating = 4.65 + (i % 7) * 0.05;
            createVolunteerProfileAndAccount(v, g, skillSets[i % skillSets.length], Math.min(5.0, rating), 5 + rng.nextInt(20));
        }

        // 7. 105 名老人健康档案（涵盖无手机纯档案老人 + 自主登录老人 + 独居/半失能/全失能）
        List<ElderProfile> elders = initElders(105, grids, buildings, elder01User, grid01.getId(), rng);

        // 绑定 zhang_family 与前两位老人（父亲张建国、母亲李秀兰）的亲情关系
        bindFamily(zhangFamily.getId(), elders.get(1).getId(), "子女", grid01.getId());
        bindFamily(zhangFamily.getId(), elders.get(2).getId(), "子女", grid01.getId());

        // 8. 生成 1 张真实本地带水印的现场示例图片供历史工单展示
        String samplePhotoUrl = createSampleWatermarkPhoto("阳光社区第一网格·1号楼", "ORD2026DEMO001");

        // 9. 生成近 6 个月 126 条历史工单、履约日志、评价、异常复核样本及账务流水
        initHistoricalOrdersAndLedgers(elders, volunteers, categories, buildings, zhangFamily, admin, grid01, samplePhotoUrl, rng);

        // 10. 亲情代际转赠样本流水（张伟 -> 父亲张建国 30 时间币）
        seedFamilyTransferSample(zhangFamily.getId(), elders.get(1).getId());

        // 11. 爱心驿站 8 款物资及兑换样本
        initMallItemsAndExchanges(vol01.getId(), zhangFamily.getId(), admin.getId());

        // 12. 敏感明文查阅审计样本日志
        SensitiveAuditLog audit = new SensitiveAuditLog();
        audit.setOperatorUserId(admin.getId());
        audit.setOperatorName(admin.getRealName());
        audit.setOperatorRole("ROLE_ADMIN");
        audit.setTargetElderId(elders.get(1).getId());
        audit.setTargetFields("[\"idCard\",\"phone\",\"roomNo\",\"chronicDiseases\"]");
        audit.setReason("季度独居高龄老人入户回访核实慢病用药清单");
        audit.setClientIp("127.0.0.1");
        audit.setRequestUri("/api/v1/elders/" + elders.get(1).getId() + "/unmask");
        auditLogMapper.insert(audit);

        log.info("[Seed] 演示数据集初始化完成：105 老人、22 志愿者、4 网格 12 楼栋、6 个月工单流水已全部落库。");
    }

    private Map<String, Long> initRolesAndPerms() {
        String[][] roles = {
                {"ROLE_ADMIN", "居委会管理员", "社区最高管理与风控复核角色"},
                {"ROLE_GRID_WORKER", "社区网格员", "负责本网格老人建档、代理登记与调度"},
                {"ROLE_VOLUNTEER", "志愿者", "公海抢单、上门打卡履约与时间币积累"},
                {"ROLE_FAMILY", "子女/家属", "亲情绑定父母、远程代客下单与代际转赠"},
                {"ROLE_ELDER", "老人", "适老化一键提报助老服务与评价"}
        };
        Map<String, Long> roleIds = new HashMap<>();
        for (String[] r : roles) {
            SysRole sr = new SysRole();
            sr.setRoleCode(r[0]);
            sr.setRoleName(r[1]);
            sr.setDescription(r[2]);
            roleMapper.insert(sr);
            roleIds.put(r[0], sr.getId());
        }

        String[][] perms = {
                {"dashboard:view", "态势感知大屏", "MENU", "/admin/dashboard", "DataAnalysis", "1"},
                {"elder:manage", "老人健康档案", "MENU", "/admin/elders", "User", "2"},
                {"elder:unmask", "申请查看敏感明文", "BUTTON", null, null, "3"},
                {"order:dispatch", "工单智能调度", "MENU", "/admin/orders", "List", "4"},
                {"order:review", "异常工单复核", "MENU", "/admin/reviews", "Warning", "5"},
                {"timebank:manage", "时间银行与驿站", "MENU", "/admin/timebank", "Coin", "6"},
                {"system:config", "RBAC与算法调参", "MENU", "/admin/system", "Setting", "7"}
        };
        List<Long> allPermIds = new ArrayList<>();
        for (String[] p : perms) {
            SysPermission sp = new SysPermission();
            sp.setParentId(0L);
            sp.setPermCode(p[0]);
            sp.setPermName(p[1]);
            sp.setPermType(p[2]);
            sp.setRoutePath(p[3]);
            sp.setIcon(p[4]);
            sp.setSortOrder(Integer.parseInt(p[5]));
            permMapper.insert(sp);
            allPermIds.add(sp.getId());
        }
        // Admin 拥有全部权限，网格员拥有大屏/档案/调度/复核查看
        for (Long pid : allPermIds) {
            SysRolePermission rp = new SysRolePermission();
            rp.setRoleId(roleIds.get("ROLE_ADMIN"));
            rp.setPermissionId(pid);
            rolePermMapper.insert(rp);
        }
        for (int i : new int[]{0, 1, 3, 4}) {
            SysRolePermission rp = new SysRolePermission();
            rp.setRoleId(roleIds.get("ROLE_GRID_WORKER"));
            rp.setPermissionId(allPermIds.get(i));
            rolePermMapper.insert(rp);
        }
        return roleIds;
    }

    private void initSysConfigs() {
        String[][] cfgs = {
                {"dispatch.weight.distance", "0.35", "DISPATCH_WEIGHT", "推荐算法地理距离权重 w1"},
                {"dispatch.weight.skill", "0.30", "DISPATCH_WEIGHT", "推荐算法技能匹配权重 w2"},
                {"dispatch.weight.rating", "0.20", "DISPATCH_WEIGHT", "推荐算法历史评分权重 w3"},
                {"dispatch.weight.load", "0.15", "DISPATCH_WEIGHT", "推荐算法空闲负载权重 w4"},
                {"dispatch.max_distance_km", "5.0", "DISPATCH_WEIGHT", "距离得分归一化上限半径(km)"},
                {"order.volunteer.max_active", "3", "ORDER_RULE", "志愿者同时在途工单上限"},
                {"order.auto_evaluate_hours", "48", "ORDER_RULE", "签出后超时自动好评小时数"},
                {"risk.geofence_radius_meters", "200", "RISK_CONTROL", "地理围栏合法半径(米)"},
                {"risk.min_duration_minutes", "5", "RISK_CONTROL", "最短有效服务时长阈值(分钟)"},
                {"risk.max_duration_multiplier", "3.0", "RISK_CONTROL", "超时异常倍数阈值(相对预估时长)"},
                {"subsidy.monthly.normal_elder", "20.00", "SUBSIDY_RULE", "普通高龄老人月度公益补贴"},
                {"subsidy.monthly.solitary", "40.00", "SUBSIDY_RULE", "独居老人月度公益补贴"},
                {"subsidy.monthly.disabled", "60.00", "SUBSIDY_RULE", "失能/半失能老人月度公益补贴"}
        };
        for (String[] c : cfgs) {
            SysConfig sc = new SysConfig();
            sc.setConfigKey(c[0]);
            sc.setConfigValue(c[1]);
            sc.setConfigGroup(c[2]);
            sc.setDescription(c[3]);
            configMapper.insert(sc);
        }
    }

    private List<CommunityGrid> initGrids() {
        Object[][] data = {
                {"GRID-01", "阳光社区第一网格（东区）", "23.354200", "116.682100", "覆盖1~3号楼及社区卫生站周边"},
                {"GRID-02", "阳光社区第二网格（南区）", "23.351800", "116.685600", "覆盖4~6号楼及长者食堂周边"},
                {"GRID-03", "阳光社区第三网格（西区）", "23.356900", "116.678500", "覆盖7~9号楼及康养公园片区"},
                {"GRID-04", "阳光社区第四网格（北区）", "23.359500", "116.684800", "覆盖10~12号楼及爱心驿站片区"}
        };
        List<CommunityGrid> list = new ArrayList<>();
        for (Object[] d : data) {
            CommunityGrid g = new CommunityGrid();
            g.setGridCode((String) d[0]);
            g.setGridName((String) d[1]);
            g.setCenterLat(new BigDecimal((String) d[2]));
            g.setCenterLng(new BigDecimal((String) d[3]));
            g.setDescription((String) d[4]);
            gridMapper.insert(g);
            list.add(g);
        }
        return list;
    }

    private List<CommunityBuilding> initBuildings(List<CommunityGrid> grids) {
        List<CommunityBuilding> list = new ArrayList<>();
        int bNo = 1;
        for (CommunityGrid g : grids) {
            for (int j = 0; j < 3; j++) {
                CommunityBuilding b = new CommunityBuilding();
                b.setGridId(g.getId());
                b.setBuildingName(bNo + "号楼");
                b.setAddressDetail("阳光家园小区" + bNo + "号楼");
                b.setLat(g.getCenterLat().add(BigDecimal.valueOf((j - 1) * 0.0005)));
                b.setLng(g.getCenterLng().add(BigDecimal.valueOf((j - 1) * 0.0006)));
                buildingMapper.insert(b);
                list.add(b);
                bNo++;
            }
        }
        return list;
    }

    private List<ServiceCategory> initCategories() {
        Object[][] cats = {
                {"MEAL", "助餐", "MEAL_DELIVERY", "1.00", "1.00", 1, "Bowl", 1},
                {"MEDICAL", "助医", "MEDICAL_ESCORT", "2.00", "1.50", 1, "FirstAidKit", 2},
                {"CLEANING", "助洁", "HOUSEKEEPING", "1.50", "1.20", 1, "Brush", 3},
                {"SHOPPING", "代购", "SHOPPING", "1.00", "1.00", 1, "ShoppingCart", 4},
                {"REPAIR", "水电维修", "REPAIR", "1.50", "1.50", 0, "Tools", 5},
                {"COMPANION", "心理陪护", "COMPANION", "1.50", "1.00", 0, "ChatDotRound", 6}
        };
        List<ServiceCategory> list = new ArrayList<>();
        for (Object[] c : cats) {
            ServiceCategory sc = new ServiceCategory();
            sc.setCategoryCode((String) c[0]);
            sc.setCategoryName((String) c[1]);
            sc.setRequiredSkillTag((String) c[2]);
            sc.setBaseHours(new BigDecimal((String) c[3]));
            sc.setDifficultyFactor(new BigDecimal((String) c[4]));
            sc.setIsHomeShortcut((Integer) c[5]);
            sc.setIcon((String) c[6]);
            sc.setSortOrder((Integer) c[7]);
            sc.setStatus(1);
            categoryMapper.insert(sc);
            list.add(sc);
        }
        return list;
    }

    private SysUser createUser(String username, String pwdHash, String realName, String phone,
                               Long gridId, int careMode, List<Long> roleIds) {
        SysUser u = new SysUser();
        u.setUsername(username);
        u.setPasswordHash(pwdHash);
        u.setRealName(realName);
        u.setPhone(phone);
        u.setGender(1);
        u.setGridId(gridId);
        u.setElderCareMode(careMode);
        u.setStatus(1);
        userMapper.insert(u);
        for (Long rid : roleIds) {
            SysUserRole ur = new SysUserRole();
            ur.setUserId(u.getId());
            ur.setRoleId(rid);
            userRoleMapper.insert(ur);
        }
        return u;
    }

    private void createVolunteerProfileAndAccount(SysUser u, CommunityGrid g, String skillsJson,
                                                  double avgRating, int completed) {
        VolunteerProfile vp = new VolunteerProfile();
        vp.setUserId(u.getId());
        vp.setSkillTags(skillsJson);
        vp.setHomeGridId(g.getId());
        vp.setHomeLat(g.getCenterLat());
        vp.setHomeLng(g.getCenterLng());
        vp.setAvgRating(BigDecimal.valueOf(avgRating).setScale(2, RoundingMode.HALF_UP));
        vp.setCompletedOrderCount(completed);
        vp.setActiveOrderCount(0);
        vp.setViolationCount(0);
        vp.setStarLevel(Math.min(5, 1 + completed / 5));
        vp.setAvailableStatus(1);
        volunteerMapper.insert(vp);

        TimeBankAccount acct = new TimeBankAccount();
        acct.setAccountNo("TBV" + String.format("%06d", u.getId()));
        acct.setUserId(u.getId());
        BigDecimal initCoins = BigDecimal.valueOf(60 + completed * 12L).setScale(2, RoundingMode.HALF_UP);
        BigDecimal initHours = BigDecimal.valueOf(completed * 1.5).setScale(2, RoundingMode.HALF_UP);
        acct.setTimeCoinBalance(initCoins);
        acct.setFrozenCoin(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        acct.setMonthlySubsidyBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        acct.setFrozenSubsidy(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        acct.setTotalVolunteerHours(initHours);
        acct.setVersion(0);
        accountMapper.insert(acct);

        insertSeedLedger("SEED-VOL-" + u.getId(), acct.getId(), "ORDER_SETTLE_IN", "TIME_COIN", "IN",
                initCoins, BigDecimal.ZERO, initCoins, null, "历史志愿服务累计时间币结转", LocalDateTime.now().minusDays(20));
        insertSeedLedger("SEED-VOL-H-" + u.getId(), acct.getId(), "ORDER_SETTLE_IN", "VOLUNTEER_HOURS", "IN",
                initHours, BigDecimal.ZERO, initHours, null, "历史志愿服务荣誉工时结转", LocalDateTime.now().minusDays(20));
    }

    private List<ElderProfile> initElders(int total, List<CommunityGrid> grids, List<CommunityBuilding> buildings,
                                          SysUser elder01User, Long creatorId, Random rng) {
        String[] surnames = {"张", "李", "王", "陈", "刘", "黄", "林", "周", "吴", "郑", "孙", "赵", "钱", "徐", "朱", "何"};
        String[] givenNames = {"建国", "秀兰", "桂英", "国庆", "淑芬", "德明", "玉梅", "志强", "秀英", "永康", "素珍", "明珠", "福生", "金花"};
        String[] diseases = {
                "高血压二级，日常低盐饮食",
                "二型糖尿病，需定期测血糖",
                "轻度骨关节炎，上下楼需搀扶",
                "冠心病史，随身备硝酸甘油",
                "视力减退，独居需定期上门探访",
                "脑梗后遗症半失能，行动不便"
        };

        List<ElderProfile> elders = new ArrayList<>();
        for (int i = 0; i < total; i++) {
            CommunityBuilding bld = buildings.get(i % buildings.size());
            ElderProfile ep = new ElderProfile();
            if (i == 0) {
                ep.setUserId(elder01User.getId());
                ep.setName("王桂兰");
                ep.setGender(2);
                ep.setAge(76);
                ep.setBirthDate(LocalDate.now().minusYears(76));
                ep.setIdCard("440507195003151001");
                ep.setPhone("13800000006");
                ep.setGridId(grids.get(0).getId());
                ep.setBuildingId(buildings.get(0).getId());
                ep.setRoomNo("1单元302室");
                ep.setIsSolitary(1);
                ep.setDisabilityLevel(0);
                ep.setChronicDiseases("高血压一级，日常需低盐配餐");
            } else if (i == 1) {
                ep.setUserId(null); // 无手机老人：张伟的父亲
                ep.setName("张建国");
                ep.setGender(1);
                ep.setAge(83);
                ep.setBirthDate(LocalDate.now().minusYears(83));
                ep.setIdCard("440507194305181234");
                ep.setPhone("13712345678");
                ep.setGridId(grids.get(0).getId());
                ep.setBuildingId(buildings.get(0).getId());
                ep.setRoomNo("2单元502室");
                ep.setIsSolitary(0);
                ep.setDisabilityLevel(1);
                ep.setChronicDiseases("高血压二级、糖尿病，行动不便需陪诊");
            } else if (i == 2) {
                ep.setUserId(null); // 无手机老人：张伟的母亲
                ep.setName("李秀兰");
                ep.setGender(2);
                ep.setAge(80);
                ep.setBirthDate(LocalDate.now().minusYears(80));
                ep.setIdCard("440507194609225678");
                ep.setPhone("13712348765");
                ep.setGridId(grids.get(0).getId());
                ep.setBuildingId(buildings.get(0).getId());
                ep.setRoomNo("2单元502室");
                ep.setIsSolitary(0);
                ep.setDisabilityLevel(0);
                ep.setChronicDiseases("轻度白内障，需要助洁与代购协助");
            } else {
                ep.setUserId(null); // 大多数高龄/失能老人无登录账号
                ep.setName(surnames[i % surnames.length] + givenNames[(i * 3) % givenNames.length]);
                ep.setGender((i % 2) + 1);
                int age = 64 + rng.nextInt(28);
                ep.setAge(age);
                ep.setBirthDate(LocalDate.now().minusYears(age).minusDays(rng.nextInt(300)));
                ep.setIdCard("440507" + (2026 - age) + "0615" + String.format("%04d", 2000 + i));
                ep.setPhone("136" + String.format("%08d", 10000000 + i * 73));
                ep.setGridId(bld.getGridId());
                ep.setBuildingId(bld.getId());
                ep.setRoomNo(((i % 3) + 1) + "单元" + (101 + (i % 6) * 100 + (i % 4)) + "室");
                int r = i % 10;
                ep.setIsSolitary(r >= 4 && r <= 6 ? 1 : 0);
                ep.setDisabilityLevel(r == 9 ? 2 : (r >= 7 ? 1 : 0));
                ep.setChronicDiseases(diseases[i % diseases.length]);
            }
            ep.setEmergencyContactName("家属联系人" + (i + 1));
            ep.setEmergencyContactPhone("135" + String.format("%08d", 80000000 + i));
            ep.setCreatedBy(creatorId);
            elderMapper.insert(ep);
            elders.add(ep);

            // 同步开立独立时间账户并发放当月公益补贴
            BigDecimal sub = ep.getDisabilityLevel() >= 1 ? new BigDecimal("60.00")
                    : (ep.getIsSolitary() == 1 ? new BigDecimal("40.00") : new BigDecimal("20.00"));
            BigDecimal coin = (i < 5) ? new BigDecimal("50.00") : new BigDecimal("20.00");
            TimeBankAccount acct = new TimeBankAccount();
            acct.setAccountNo("TBE" + String.format("%06d", ep.getId()));
            acct.setUserId(ep.getUserId());
            acct.setElderId(ep.getId());
            acct.setTimeCoinBalance(coin);
            acct.setFrozenCoin(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            acct.setMonthlySubsidyBalance(sub);
            acct.setFrozenSubsidy(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            acct.setTotalVolunteerHours(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            acct.setVersion(0);
            accountMapper.insert(acct);

            insertSeedLedger("SUB-INIT-" + ep.getId(), acct.getId(), "SUBSIDY_GRANT", "SUBSIDY", "IN",
                    sub, BigDecimal.ZERO, sub, null, "建档自动发放当月社区公益补贴", LocalDateTime.now().minusDays(15));
        }
        return elders;
    }

    private void bindFamily(Long familyUserId, Long elderId, String relation, Long verifierId) {
        FamilyElderBind bind = new FamilyElderBind();
        bind.setFamilyUserId(familyUserId);
        bind.setElderId(elderId);
        bind.setRelationType(relation);
        bind.setBindStatus("APPROVED");
        bind.setVerifyMethod("ID_CARD_LAST4");
        bind.setVerifiedBy(verifierId);
        familyBindMapper.insert(bind);
    }

    private void initHistoricalOrdersAndLedgers(List<ElderProfile> elders, List<SysUser> volunteers,
                                                List<ServiceCategory> categories, List<CommunityBuilding> buildings,
                                                SysUser zhangFamily, SysUser admin, SysUser grid01,
                                                String samplePhotoUrl, Random rng) {
        Map<Long, CommunityBuilding> bldMap = new HashMap<>();
        buildings.forEach(b -> bldMap.put(b.getId(), b));

        // 1. 生成近 6 个月 112 条历史已完结工单（撑起 ECharts 6 个月趋势、网格热力、满意度）
        for (int i = 0; i < 112; i++) {
            int daysAgo = 2 + rng.nextInt(175);
            LocalDateTime createdAt = LocalDateTime.now().minusDays(daysAgo).minusHours(rng.nextInt(10));
            LocalDateTime acceptedAt = createdAt.plusMinutes(5 + rng.nextInt(25));
            LocalDateTime checkinAt = acceptedAt.plusMinutes(20 + rng.nextInt(40));
            ServiceCategory cat = categories.get(rng.nextInt(categories.size()));
            int actualMin = (int) (cat.getBaseHours().doubleValue() * 60) + rng.nextInt(20) - 5;
            LocalDateTime checkoutAt = checkinAt.plusMinutes(Math.max(15, actualMin));
            LocalDateTime completedAt = checkoutAt.plusHours(2);

            ElderProfile elder = elders.get(rng.nextInt(elders.size()));
            SysUser vol = volunteers.get(rng.nextInt(volunteers.size()));
            CommunityBuilding bld = bldMap.get(elder.getBuildingId());

            BigDecimal coins = cat.getBaseHours().multiply(cat.getDifficultyFactor()).multiply(BigDecimal.TEN)
                    .setScale(2, RoundingMode.HALF_UP);

            ServiceOrder o = new ServiceOrder();
            o.setOrderNo("ORD2026H" + String.format("%05d", i + 1));
            o.setElderId(elder.getId());
            o.setCategoryId(cat.getId());
            boolean isZhangParent = elder.getId().equals(elders.get(1).getId()) || elder.getId().equals(elders.get(2).getId());
            if (isZhangParent) {
                o.setOrderChannel("FAMILY_PROXY");
                o.setCreatorUserId(zhangFamily.getId());
            } else if (elder.getUserId() != null) {
                o.setOrderChannel("ELDER_SELF");
                o.setCreatorUserId(elder.getUserId());
            } else {
                o.setOrderChannel("GRID_PROXY");
                o.setCreatorUserId(grid01.getId());
            }
            o.setVolunteerUserId(vol.getId());
            o.setDispatchMode(i % 3 == 0 ? "SMART_DISPATCH" : "POOL_GRAB");
            o.setUrgencyLevel(i % 5 == 0 ? "URGENT" : "NORMAL");
            o.setServiceGridId(elder.getGridId());
            o.setServiceBuildingId(elder.getBuildingId());
            o.setServiceRoomNo(elder.getRoomNo());
            o.setServiceLat(bld.getLat());
            o.setServiceLng(bld.getLng());
            o.setAppointmentTime(checkinAt);
            o.setRemark("居家" + cat.getCategoryName() + "常规帮扶服务");
            o.setEstimatedHours(cat.getBaseHours());
            o.setDifficultyFactor(cat.getDifficultyFactor());
            o.setEstimatedCoins(coins);
            o.setFrozenSubsidyAmount(coins);
            o.setFrozenCoinAmount(BigDecimal.ZERO);
            o.setActualMinutes(actualMin);
            o.setSettledCoins(coins);
            o.setStatus("COMPLETED");
            o.setRiskFlag(0);
            o.setVersion(2);
            o.setCreatedAt(createdAt);
            o.setAcceptedAt(acceptedAt);
            o.setCheckinAt(checkinAt);
            o.setCheckoutAt(checkoutAt);
            o.setCompletedAt(completedAt);
            orderMapper.insert(o);

            OrderFulfillmentLog outLog = new OrderFulfillmentLog();
            outLog.setOrderId(o.getId());
            outLog.setVolunteerUserId(vol.getId());
            outLog.setActionType("CHECK_OUT");
            outLog.setLat(bld.getLat());
            outLog.setLng(bld.getLng());
            outLog.setDistanceMeters(BigDecimal.valueOf(18 + rng.nextInt(80)));
            outLog.setGeofencePassed(1);
            outLog.setIsMockLocation(0);
            outLog.setPhotoUrls("[\"" + samplePhotoUrl + "\"]");
            outLog.setRemark("按时完成上门服务");
            outLog.setCreatedAt(checkoutAt);
            fulfillmentLogMapper.insert(outLog);

            OrderEvaluation eval = new OrderEvaluation();
            eval.setOrderId(o.getId());
            eval.setEvaluatorUserId(o.getCreatorUserId());
            int rating = rng.nextInt(10) < 7 ? 5 : (rng.nextInt(10) < 8 ? 4 : 3);
            eval.setElderRating(rating);
            eval.setElderComment(rating == 5 ? "志愿者非常细心周到，老人很满意！" : "服务准时，态度很好。");
            eval.setIsComplaint(0);
            eval.setIsAutoRated(0);
            eval.setCreatedAt(completedAt);
            evalMapper.insert(eval);
        }

        // 2. 生成 8 条公海待接单工单（PENDING，供答辩现场演示抢单与智能推荐派单）
        for (int i = 0; i < 8; i++) {
            ElderProfile elder = elders.get(i + 1);
            ServiceCategory cat = categories.get(i % categories.size());
            CommunityBuilding bld = bldMap.get(elder.getBuildingId());
            BigDecimal coins = cat.getBaseHours().multiply(cat.getDifficultyFactor()).multiply(BigDecimal.TEN)
                    .setScale(2, RoundingMode.HALF_UP);
            ServiceOrder o = new ServiceOrder();
            o.setOrderNo("ORD2026POOL" + String.format("%03d", i + 1));
            o.setElderId(elder.getId());
            o.setCategoryId(cat.getId());
            boolean isZhangParent = i < 2;
            o.setOrderChannel(isZhangParent ? "FAMILY_PROXY" : "GRID_PROXY");
            o.setCreatorUserId(isZhangParent ? zhangFamily.getId() : grid01.getId());
            o.setUrgencyLevel(i < 3 ? "URGENT" : "NORMAL");
            o.setServiceGridId(elder.getGridId());
            o.setServiceBuildingId(elder.getBuildingId());
            o.setServiceRoomNo(elder.getRoomNo());
            o.setServiceLat(bld.getLat());
            o.setServiceLng(bld.getLng());
            o.setAppointmentTime(LocalDateTime.now().plusHours(3 + i));
            o.setRemark("待接单演示：" + elder.getName() + "需要" + cat.getCategoryName() + "服务");
            o.setEstimatedHours(cat.getBaseHours());
            o.setDifficultyFactor(cat.getDifficultyFactor());
            o.setEstimatedCoins(coins);
            o.setFrozenSubsidyAmount(coins);
            o.setFrozenCoinAmount(BigDecimal.ZERO);
            o.setStatus("PENDING");
            o.setRiskFlag(0);
            o.setVersion(0);
            orderMapper.insert(o);
        }

        // 3. 生成 4 条异常待复核工单（REVIEW_REQUIRED，涵盖围栏偏离/时长过短/低分投诉，供管理员复核台现场演示）
        String[][] riskCases = {
                {"[\"GEOFENCE_EXCEED\"]", "485.60", "45", "4", "打卡坐标偏离目标楼栋 485 米，触发地理围栏异常拦截"},
                {"[\"DURATION_SHORT\"]", "32.10", "3", "5", "实际服务时长仅 3 分钟（低于 5 分钟阈值），疑似刷单拦截"},
                {"[\"LOW_RATING\",\"COMPLAINT\"]", "25.40", "55", "2", "家属反馈未按约定整理厨房且评分 2 星，触发申诉复核"},
                {"[\"GEOFENCE_EXCEED\",\"DURATION_SHORT\"]", "620.00", "2", "2", "同时触发围栏超距与超短时长双风控"}
        };
        for (int i = 0; i < riskCases.length; i++) {
            ElderProfile elder = elders.get(10 + i);
            SysUser vol = volunteers.get(2 + i);
            ServiceCategory cat = categories.get(i % 4);
            CommunityBuilding bld = bldMap.get(elder.getBuildingId());
            BigDecimal coins = cat.getBaseHours().multiply(cat.getDifficultyFactor()).multiply(BigDecimal.TEN)
                    .setScale(2, RoundingMode.HALF_UP);
            ServiceOrder o = new ServiceOrder();
            o.setOrderNo("ORD2026RISK" + String.format("%03d", i + 1));
            o.setElderId(elder.getId());
            o.setCategoryId(cat.getId());
            o.setOrderChannel("GRID_PROXY");
            o.setCreatorUserId(grid01.getId());
            o.setVolunteerUserId(vol.getId());
            o.setDispatchMode("POOL_GRAB");
            o.setUrgencyLevel("NORMAL");
            o.setServiceGridId(elder.getGridId());
            o.setServiceBuildingId(elder.getBuildingId());
            o.setServiceRoomNo(elder.getRoomNo());
            o.setServiceLat(bld.getLat());
            o.setServiceLng(bld.getLng());
            o.setAppointmentTime(LocalDateTime.now().minusHours(6));
            o.setRemark(riskCases[i][4]);
            o.setEstimatedHours(cat.getBaseHours());
            o.setDifficultyFactor(cat.getDifficultyFactor());
            o.setEstimatedCoins(coins);
            o.setFrozenSubsidyAmount(coins);
            o.setFrozenCoinAmount(BigDecimal.ZERO);
            o.setActualMinutes(Integer.parseInt(riskCases[i][2]));
            o.setStatus("REVIEW_REQUIRED");
            o.setRiskFlag(1);
            o.setRiskReasons(riskCases[i][0]);
            o.setVersion(2);
            o.setCreatedAt(LocalDateTime.now().minusHours(10));
            o.setAcceptedAt(LocalDateTime.now().minusHours(9));
            o.setCheckinAt(LocalDateTime.now().minusHours(7));
            o.setCheckoutAt(LocalDateTime.now().minusHours(6));
            orderMapper.insert(o);

            OrderFulfillmentLog log = new OrderFulfillmentLog();
            log.setOrderId(o.getId());
            log.setVolunteerUserId(vol.getId());
            log.setActionType("CHECK_OUT");
            log.setLat(bld.getLat().add(new BigDecimal("0.004000")));
            log.setLng(bld.getLng());
            log.setDistanceMeters(new BigDecimal(riskCases[i][1]));
            log.setGeofencePassed(Double.parseDouble(riskCases[i][1]) <= 200.0 ? 1 : 0);
            log.setIsMockLocation(1);
            log.setPhotoUrls("[\"" + samplePhotoUrl + "\"]");
            log.setRemark("系统自动捕获异常履约样本");
            fulfillmentLogMapper.insert(log);

            OrderEvaluation ev = new OrderEvaluation();
            ev.setOrderId(o.getId());
            ev.setEvaluatorUserId(grid01.getId());
            ev.setElderRating(Integer.parseInt(riskCases[i][3]));
            ev.setElderComment(riskCases[i][4]);
            ev.setIsComplaint(riskCases[i][0].contains("COMPLAINT") ? 1 : 0);
            ev.setComplaintReason(riskCases[i][0].contains("COMPLAINT") ? "服务未达预期申请居委会核查" : null);
            ev.setIsAutoRated(0);
            evalMapper.insert(ev);

            OrderAnomalyReview rev = new OrderAnomalyReview();
            rev.setOrderId(o.getId());
            rev.setRiskTypes(riskCases[i][0]);
            rev.setDecision("PENDING");
            reviewMapper.insert(rev);
        }
    }

    private void seedFamilyTransferSample(Long familyUserId, Long fatherElderId) {
        TimeBankAccount from = accountMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<TimeBankAccount>()
                        .eq(TimeBankAccount::getUserId, familyUserId));
        TimeBankAccount to = accountMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<TimeBankAccount>()
                        .eq(TimeBankAccount::getElderId, fatherElderId));
        if (from != null && to != null) {
            BigDecimal amt = new BigDecimal("30.00");
            BigDecimal fBefore = from.getTimeCoinBalance();
            from.setTimeCoinBalance(fBefore.subtract(amt));
            accountMapper.updateById(from);
            BigDecimal tBefore = to.getTimeCoinBalance();
            to.setTimeCoinBalance(tBefore.add(amt));
            accountMapper.updateById(to);

            String bizNo = "TRF2026DEMO001";
            insertSeedLedger(bizNo, from.getId(), "TRANSFER_OUT", "TIME_COIN", "OUT",
                    amt, fBefore, from.getTimeCoinBalance(), to.getId(), "给父亲张建国转赠志愿时间币", LocalDateTime.now().minusDays(3));
            insertSeedLedger(bizNo, to.getId(), "TRANSFER_IN", "TIME_COIN", "IN",
                    amt, tBefore, to.getTimeCoinBalance(), from.getId(), "收到儿子张伟亲情转赠时间币", LocalDateTime.now().minusDays(3));
        }
    }

    private void initMallItemsAndExchanges(Long volUserId, Long familyUserId, Long adminId) {
        Object[][] items = {
                {"MALL-01", "5kg 东北生态大米", "米面粮油", "40.00", 50, "社区爱心驿站直领，优质五常新米"},
                {"MALL-02", "非转基因压榨花生油 2.5L", "米面粮油", "55.00", 35, "一级物理压榨花生油"},
                {"MALL-03", "家用语音播报电子血压计", "健康器材", "120.00", 15, "大屏背光+真人语音播报，适合长辈居家监测"},
                {"MALL-04", "指夹式血氧心率监测仪", "健康器材", "80.00", 25, "一键测量血氧饱和度与脉率"},
                {"MALL-05", "社区长者食堂 5 次助餐券", "便民服务券", "35.00", 100, "凭核销码在社区长者食堂直接抵扣营养套餐"},
                {"MALL-06", "爱心驿站免费理发券", "便民服务券", "15.00", 80, "每周二、四社区公益理发室通用"},
                {"MALL-07", "家用应急医药急救包", "健康器材", "30.00", 40, "含碘伏、创可贴、体温计与弹性绷带"},
                {"MALL-08", "优先居家深度保洁权益券", "便民服务券", "60.00", 20, "可优先预约社区专业家政志愿团队上门"}
        };
        List<MallItem> created = new ArrayList<>();
        for (Object[] it : items) {
            MallItem mi = new MallItem();
            mi.setItemCode((String) it[0]);
            mi.setItemName((String) it[1]);
            mi.setCategory((String) it[2]);
            mi.setRequiredCoins(new BigDecimal((String) it[3]));
            mi.setStock((Integer) it[4]);
            mi.setStatus(1);
            mi.setDescription((String) it[5]);
            mi.setVersion(0);
            mallItemMapper.insert(mi);
            created.add(mi);
        }

        // 一条待核销演示单（核销码 DEMO8888），一条已核销样本
        TimeBankAccount volAcct = accountMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<TimeBankAccount>()
                        .eq(TimeBankAccount::getUserId, volUserId));
        if (volAcct != null) {
            MallExchangeOrder ex1 = new MallExchangeOrder();
            ex1.setExchangeNo("EXC2026DEMO001");
            ex1.setUserId(volUserId);
            ex1.setAccountId(volAcct.getId());
            ex1.setItemId(created.get(0).getId());
            ex1.setItemName(created.get(0).getItemName());
            ex1.setQuantity(1);
            ex1.setTotalCoins(created.get(0).getRequiredCoins());
            ex1.setVerifyCode("DEMO8888");
            ex1.setStatus("PENDING_VERIFY");
            exchangeMapper.insert(ex1);

            MallExchangeOrder ex2 = new MallExchangeOrder();
            ex2.setExchangeNo("EXC2026DEMO002");
            ex2.setUserId(familyUserId);
            ex2.setAccountId(volAcct.getId());
            ex2.setItemId(created.get(5).getId());
            ex2.setItemName(created.get(5).getItemName());
            ex2.setQuantity(1);
            ex2.setTotalCoins(created.get(5).getRequiredCoins());
            ex2.setVerifyCode("DONE6666");
            ex2.setStatus("VERIFIED");
            ex2.setVerifiedBy(adminId);
            ex2.setVerifiedAt(LocalDateTime.now().minusDays(2));
            exchangeMapper.insert(ex2);
        }
    }

    private void insertSeedLedger(String bizNo, Long accountId, String bizType, String assetType,
                                  String direction, BigDecimal amount, BigDecimal before, BigDecimal after,
                                  Long counterpartyId, String remark, LocalDateTime time) {
        TimeBankLedger l = new TimeBankLedger();
        l.setLedgerNo("LDG" + UUID.randomUUID().toString().replace("-", "").substring(0, 20).toUpperCase());
        l.setBizNo(bizNo);
        l.setAccountId(accountId);
        l.setBizType(bizType);
        l.setAssetType(assetType);
        l.setDirection(direction);
        l.setAmount(amount);
        l.setBalanceBefore(before);
        l.setBalanceAfter(after);
        l.setCounterpartyAccountId(counterpartyId);
        l.setRemark(remark);
        l.setCreatedAt(time);
        ledgerMapper.insert(l);
    }

    private String createSampleWatermarkPhoto(String gridLabel, String orderNo) {
        try {
            BufferedImage img = new BufferedImage(800, 520, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            GradientPaint gp = new GradientPaint(0, 0, new Color(224, 242, 254), 800, 520, new Color(240, 253, 244));
            g.setPaint(gp);
            g.fillRect(0, 0, 800, 520);
            g.setColor(new Color(15, 76, 129));
            g.setFont(new Font("Microsoft YaHei", Font.BOLD, 30));
            g.drawString("智慧社区居家养老互助 · 现场履约示例图", 110, 220);
            g.setColor(new Color(51, 65, 85));
            g.setFont(new Font("Microsoft YaHei", Font.PLAIN, 20));
            g.drawString("右下角水印由后端 Java Graphics2D 自动加盖，不可篡改", 150, 270);
            g.dispose();
            return WatermarkUtil.saveBufferedImageWithWatermark(
                    img, Paths.get(uploadBaseDir), gridLabel, orderNo, LocalDateTime.now());
        } catch (Exception e) {
            return "/uploads/watermark/sample.jpg";
        }
    }
}
