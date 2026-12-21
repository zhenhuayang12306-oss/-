package com.eldercare.module.elder.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eldercare.common.exception.BusinessException;
import com.eldercare.common.result.ErrorCode;
import com.eldercare.common.result.PageResult;
import com.eldercare.common.sensitive.SensitiveContextHolder;
import com.eldercare.module.auth.entity.SysRole;
import com.eldercare.module.auth.entity.SysUser;
import com.eldercare.module.auth.entity.SysUserRole;
import com.eldercare.module.auth.mapper.SysRoleMapper;
import com.eldercare.module.auth.mapper.SysUserMapper;
import com.eldercare.module.auth.mapper.SysUserRoleMapper;
import com.eldercare.module.elder.entity.ElderProfile;
import com.eldercare.module.elder.entity.FamilyElderBind;
import com.eldercare.module.elder.mapper.ElderProfileMapper;
import com.eldercare.module.elder.mapper.FamilyElderBindMapper;
import com.eldercare.module.elder.vo.ElderProfileVO;
import com.eldercare.module.system.entity.CommunityBuilding;
import com.eldercare.module.system.entity.CommunityGrid;
import com.eldercare.module.system.entity.SensitiveAuditLog;
import com.eldercare.module.system.mapper.CommunityBuildingMapper;
import com.eldercare.module.system.mapper.CommunityGridMapper;
import com.eldercare.module.system.mapper.SensitiveAuditLogMapper;
import com.eldercare.module.timebank.entity.TimeBankAccount;
import com.eldercare.module.timebank.mapper.TimeBankAccountMapper;
import com.eldercare.module.timebank.service.TimeBankLedgerService;
import com.eldercare.security.LoginUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.Period;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ElderService {

    private final ElderProfileMapper elderMapper;
    private final FamilyElderBindMapper familyBindMapper;
    private final CommunityGridMapper gridMapper;
    private final CommunityBuildingMapper buildingMapper;
    private final TimeBankAccountMapper timeBankAccountMapper;
    private final TimeBankLedgerService ledgerService;
    private final SensitiveAuditLogMapper auditLogMapper;
    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final PasswordEncoder passwordEncoder;
    private final ObjectMapper objectMapper;

    @Transactional(rollbackFor = Exception.class)
    public ElderProfileVO createElder(ElderProfile req, LoginUser operator) {
        if (operator.hasRole("ROLE_GRID_WORKER") && !operator.hasRole("ROLE_ADMIN")
                && operator.getGridId() != null && !Objects.equals(operator.getGridId(), req.getGridId())) {
            throw new BusinessException(ErrorCode.GRID_SCOPE_DENIED);
        }
        if (req.getBirthDate() != null) {
            req.setAge(Period.between(req.getBirthDate(), LocalDate.now()).getYears());
        }
        req.setCreatedBy(operator.getUserId());
        if (req.getIsSolitary() == null) req.setIsSolitary(0);
        if (req.getDisabilityLevel() == null) req.setDisabilityLevel(0);
        elderMapper.insert(req);

        // 同步初始化独立时间银行账户并发放首月公益补贴
        ledgerService.initAccountForElder(req);
        return toVO(req);
    }

    public PageResult<ElderProfileVO> listElders(long pageNum, long pageSize, Long gridId,
                                                 Integer isSolitary, Integer disabilityLevel, String keyword) {
        LambdaQueryWrapper<ElderProfile> qw = new LambdaQueryWrapper<>();
        if (gridId != null) qw.eq(ElderProfile::getGridId, gridId);
        if (isSolitary != null) qw.eq(ElderProfile::getIsSolitary, isSolitary);
        if (disabilityLevel != null) qw.eq(ElderProfile::getDisabilityLevel, disabilityLevel);
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like(ElderProfile::getName, keyword).or().like(ElderProfile::getPhone, keyword));
        }
        qw.orderByDesc(ElderProfile::getId);
        Page<ElderProfile> page = elderMapper.selectPage(new Page<>(pageNum, pageSize), qw);
        List<ElderProfileVO> vos = batchToVO(page.getRecords());
        return PageResult.of(page.getTotal(), pageNum, pageSize, vos);
    }

    public ElderProfileVO getElderDetail(Long elderId, LoginUser currentUser) {
        ElderProfile elder = elderMapper.selectById(elderId);
        if (elder == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        boolean isSelf = Objects.equals(elder.getUserId(), currentUser.getUserId());
        boolean isBound = isFamilyBound(currentUser.getUserId(), elderId);
        boolean isStaff = currentUser.hasRole("ROLE_ADMIN") || currentUser.hasRole("ROLE_GRID_WORKER");
        if (!isSelf && !isBound && !isStaff) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED, "无权查阅该老人健康档案");
        }
        // 本人或已审核通过的绑定亲属放行对应老人 ID
        if (isSelf || isBound) {
            SensitiveContextHolder.allowElderId(elderId);
        }
        return toVO(elder);
    }

    /**
     * 校验当前用户是否有权访问指定老人的时间银行账户与流水
     */
    public void assertCanAccessElderAccount(Long elderId, LoginUser currentUser) {
        ElderProfile elder = elderMapper.selectById(elderId);
        if (elder == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        boolean isSelf = Objects.equals(elder.getUserId(), currentUser.getUserId());
        boolean isBound = isFamilyBound(currentUser.getUserId(), elderId);
        boolean isStaff = currentUser.hasRole("ROLE_ADMIN") || currentUser.hasRole("ROLE_GRID_WORKER");
        if (!isSelf && !isBound && !isStaff) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED, "无权访问非本人或未绑定长辈的时间银行账户");
        }
    }

    public ElderProfileVO getMyElderProfile(LoginUser currentUser) {
        ElderProfile elder = elderMapper.selectOne(
                new LambdaQueryWrapper<ElderProfile>().eq(ElderProfile::getUserId, currentUser.getUserId()));
        if (elder == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "当前账号未绑定老人健康档案");
        }
        SensitiveContextHolder.allowElderId(elder.getId());
        return toVO(elder);
    }

    /**
     * 居委会管理员申请查看老人敏感信息明文：强制先落库审计日志，再开启 forceUnmask
     */
    @Transactional(rollbackFor = Exception.class)
    public ElderProfileVO unmaskElderWithAudit(Long elderId, String reason, List<String> fields,
                                               LoginUser admin, String clientIp, String requestUri) {
        if (reason == null || reason.trim().length() < 4) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "明文查阅事由不少于 4 个字");
        }
        ElderProfile elder = elderMapper.selectById(elderId);
        if (elder == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        List<String> targetFields = (fields != null && !fields.isEmpty())
                ? fields : List.of("idCard", "phone", "roomNo", "chronicDiseases");

        SensitiveAuditLog log = new SensitiveAuditLog();
        log.setOperatorUserId(admin.getUserId());
        log.setOperatorName(admin.getRealName());
        log.setOperatorRole("ROLE_ADMIN");
        log.setTargetElderId(elderId);
        try {
            log.setTargetFields(objectMapper.writeValueAsString(targetFields));
        } catch (Exception e) {
            log.setTargetFields("[\"idCard\",\"phone\",\"roomNo\",\"chronicDiseases\"]");
        }
        log.setReason(reason.trim());
        log.setClientIp(clientIp != null ? clientIp : "127.0.0.1");
        log.setRequestUri(requestUri);
        auditLogMapper.insert(log);

        // 审计落库成功后才开启当前线程明文放行标记
        SensitiveContextHolder.enableForceUnmask();
        ElderProfileVO vo = toVO(elder);
        vo.setAuditLogId(log.getId());
        return vo;
    }

    /**
     * 无手机老人绑定手机号认领登录账号（零账务迁移，直接回填 elder_profile.user_id 与 time_bank_account.user_id）
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> claimAccountForElder(Long elderId, String username, String phone, String password) {
        ElderProfile elder = elderMapper.selectById(elderId);
        if (elder == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        if (elder.getUserId() != null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "该老人档案已绑定登录账号");
        }
        SysUser u = new SysUser();
        u.setUsername(username != null && !username.isBlank() ? username : "elder_" + elderId);
        u.setPhone(phone);
        u.setRealName(elder.getName());
        u.setPasswordHash(passwordEncoder.encode(password != null && !password.isBlank() ? password : "123456"));
        u.setGridId(elder.getGridId());
        u.setElderCareMode(1); // 认领默认开启长辈关怀模式
        u.setStatus(1);
        userMapper.insert(u);

        SysRole elderRole = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>().eq(SysRole::getRoleCode, "ROLE_ELDER"));
        if (elderRole != null) {
            SysUserRole ur = new SysUserRole();
            ur.setUserId(u.getId());
            ur.setRoleId(elderRole.getId());
            userRoleMapper.insert(ur);
        }

        elder.setUserId(u.getId());
        if (elder.getPhone() == null || elder.getPhone().isBlank()) {
            elder.setPhone(phone);
        }
        elderMapper.updateById(elder);

        TimeBankAccount acct = timeBankAccountMapper.selectOne(
                new LambdaQueryWrapper<TimeBankAccount>().eq(TimeBankAccount::getElderId, elderId));
        if (acct != null) {
            acct.setUserId(u.getId());
            timeBankAccountMapper.updateById(acct);
        }
        return Map.of("userId", u.getId(), "username", u.getUsername(), "elderId", elderId);
    }

    /**
     * 子女申请亲情绑定（输入老人姓名 + 身份证后四位自动通过，否则待网格员审核）
     */
    @Transactional(rollbackFor = Exception.class)
    public FamilyElderBind applyFamilyBind(Long familyUserId, String elderName, String idCardLast4, String relationType) {
        List<ElderProfile> candidates = elderMapper.selectList(
                new LambdaQueryWrapper<ElderProfile>().eq(ElderProfile::getName, elderName.trim()));
        if (candidates.isEmpty()) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "未找到该姓名的老人健康档案");
        }
        ElderProfile matched = null;
        boolean autoApproved = false;
        if (idCardLast4 != null && idCardLast4.trim().length() == 4) {
            String suffix = idCardLast4.trim().toUpperCase();
            for (ElderProfile c : candidates) {
                if (c.getIdCard() != null && c.getIdCard().toUpperCase().endsWith(suffix)) {
                    matched = c;
                    autoApproved = true;
                    break;
                }
            }
        }
        if (matched == null) {
            matched = candidates.get(0);
        }

        FamilyElderBind existing = familyBindMapper.selectOne(new LambdaQueryWrapper<FamilyElderBind>()
                .eq(FamilyElderBind::getFamilyUserId, familyUserId)
                .eq(FamilyElderBind::getElderId, matched.getId()));
        if (existing != null) {
            return existing;
        }

        FamilyElderBind bind = new FamilyElderBind();
        bind.setFamilyUserId(familyUserId);
        bind.setElderId(matched.getId());
        bind.setRelationType(relationType != null && !relationType.isBlank() ? relationType : "子女");
        bind.setVerifyMethod(autoApproved ? "ID_CARD_LAST4" : "GRID_APPROVAL");
        bind.setBindStatus(autoApproved ? "APPROVED" : "PENDING");
        familyBindMapper.insert(bind);
        return bind;
    }

    public List<Map<String, Object>> listMyBoundElders(Long familyUserId) {
        List<FamilyElderBind> binds = familyBindMapper.selectList(new LambdaQueryWrapper<FamilyElderBind>()
                .eq(FamilyElderBind::getFamilyUserId, familyUserId)
                .orderByDesc(FamilyElderBind::getCreatedAt));
        if (binds.isEmpty()) {
            return List.of();
        }
        List<Long> elderIds = binds.stream().map(FamilyElderBind::getElderId).toList();
        // 严格仅对已审核通过（APPROVED）的亲情绑定放行敏感信息明文，防止待审/驳回记录绕过脱敏
        binds.stream()
                .filter(b -> "APPROVED".equals(b.getBindStatus()))
                .map(FamilyElderBind::getElderId)
                .forEach(SensitiveContextHolder::allowElderId);
        Map<Long, ElderProfileVO> voMap = batchToVO(elderMapper.selectBatchIds(elderIds))
                .stream().collect(Collectors.toMap(ElderProfileVO::getId, v -> v));

        List<Map<String, Object>> res = new ArrayList<>();
        for (FamilyElderBind b : binds) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("bindId", b.getId());
            item.put("relationType", b.getRelationType());
            item.put("bindStatus", b.getBindStatus());
            item.put("elder", voMap.get(b.getElderId()));
            res.add(item);
        }
        return res;
    }

    public void auditFamilyBind(Long bindId, boolean approve, Long reviewerId) {
        FamilyElderBind bind = familyBindMapper.selectById(bindId);
        if (bind == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        bind.setBindStatus(approve ? "APPROVED" : "REJECTED");
        bind.setVerifiedBy(reviewerId);
        familyBindMapper.updateById(bind);
    }

    public boolean isFamilyBound(Long userId, Long elderId) {
        return familyBindMapper.selectCount(new LambdaQueryWrapper<FamilyElderBind>()
                .eq(FamilyElderBind::getFamilyUserId, userId)
                .eq(FamilyElderBind::getElderId, elderId)
                .eq(FamilyElderBind::getBindStatus, "APPROVED")) > 0;
    }

    private ElderProfileVO toVO(ElderProfile e) {
        return batchToVO(List.of(e)).get(0);
    }

    private List<ElderProfileVO> batchToVO(List<ElderProfile> list) {
        if (list == null || list.isEmpty()) {
            return List.of();
        }
        Map<Long, String> gridNames = gridMapper.selectList(null).stream()
                .collect(Collectors.toMap(CommunityGrid::getId, CommunityGrid::getGridName, (a, b) -> a));
        Map<Long, String> bldNames = buildingMapper.selectList(null).stream()
                .collect(Collectors.toMap(CommunityBuilding::getId, CommunityBuilding::getBuildingName, (a, b) -> a));
        List<Long> ids = list.stream().map(ElderProfile::getId).toList();
        Map<Long, TimeBankAccount> acctMap = timeBankAccountMapper.selectList(
                        new LambdaQueryWrapper<TimeBankAccount>().in(TimeBankAccount::getElderId, ids))
                .stream().collect(Collectors.toMap(TimeBankAccount::getElderId, a -> a, (a, b) -> a));

        return list.stream().map(e -> {
            ElderProfileVO vo = new ElderProfileVO();
            vo.setId(e.getId());
            vo.setUserId(e.getUserId());
            vo.setName(e.getName());
            vo.setGender(e.getGender());
            vo.setBirthDate(e.getBirthDate());
            vo.setAge(e.getAge());
            vo.setIdCard(e.getIdCard());
            vo.setPhone(e.getPhone());
            vo.setGridId(e.getGridId());
            vo.setGridName(gridNames.getOrDefault(e.getGridId(), "社区网格"));
            vo.setBuildingId(e.getBuildingId());
            vo.setBuildingName(bldNames.getOrDefault(e.getBuildingId(), "楼栋"));
            vo.setRoomNo(e.getRoomNo());
            vo.setIsSolitary(e.getIsSolitary());
            vo.setDisabilityLevel(e.getDisabilityLevel());
            vo.setChronicDiseases(e.getChronicDiseases());
            vo.setEmergencyContactName(e.getEmergencyContactName());
            vo.setEmergencyContactPhone(e.getEmergencyContactPhone());
            vo.setHasLoginAccount(e.getUserId() != null);
            vo.setCreatedAt(e.getCreatedAt());
            TimeBankAccount acct = acctMap.get(e.getId());
            if (acct != null) {
                vo.setTimeCoinBalance(acct.getTimeCoinBalance());
                vo.setMonthlySubsidyBalance(acct.getMonthlySubsidyBalance());
                vo.setFrozenCoin(acct.getFrozenCoin());
                vo.setFrozenSubsidy(acct.getFrozenSubsidy());
            }
            return vo;
        }).toList();
    }
}
