package com.eldercare.module.auth.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eldercare.common.sensitive.MaskUtil;
import com.eldercare.common.exception.BusinessException;
import com.eldercare.common.result.ErrorCode;
import com.eldercare.common.result.PageResult;
import com.eldercare.module.auth.entity.*;
import com.eldercare.module.auth.mapper.*;
import com.eldercare.module.elder.entity.VolunteerProfile;
import com.eldercare.module.elder.mapper.VolunteerProfileMapper;
import com.eldercare.module.system.entity.CommunityGrid;
import com.eldercare.module.system.mapper.CommunityGridMapper;
import com.eldercare.module.timebank.entity.TimeBankAccount;
import com.eldercare.module.timebank.mapper.TimeBankAccountMapper;
import com.eldercare.security.JwtAuthenticationFilter;
import com.eldercare.security.JwtTokenProvider;
import com.eldercare.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysPermissionMapper permissionMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysRolePermissionMapper rolePermissionMapper;
    private final VolunteerProfileMapper volunteerProfileMapper;
    private final TimeBankAccountMapper timeBankAccountMapper;
    private final CommunityGridMapper gridMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final StringRedisTemplate redisTemplate;

    public Map<String, Object> login(String username, String password) {
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .and(w -> w.eq(SysUser::getUsername, username).or().eq(SysUser::getPhone, username)));
        if (user == null || user.getStatus() == null || user.getStatus() != 1
                || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.BAD_CREDENTIALS);
        }

        Set<String> roles = getUserRoleCodes(user.getId());
        Set<String> perms = getUserPermCodes(user.getId());
        String token = jwtTokenProvider.createToken(
                user.getId(), user.getUsername(), user.getRealName(), user.getGridId(), roles, perms);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("accessToken", token);
        data.put("expiresIn", jwtTokenProvider.getExpirationSeconds());
        data.put("user", buildUserInfo(user, roles, perms));
        return data;
    }

    public void logout(LoginUser loginUser) {
        if (loginUser != null && loginUser.getTokenJti() != null) {
            redisTemplate.opsForValue().set(
                    JwtAuthenticationFilter.BLACKLIST_PREFIX + loginUser.getTokenJti(),
                    "1",
                    Duration.ofSeconds(jwtTokenProvider.getExpirationSeconds()));
        }
    }

    public Map<String, Object> getCurrentUserInfo(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        return buildUserInfo(user, getUserRoleCodes(userId), getUserPermCodes(userId));
    }

    public void updateCareMode(Long userId, boolean elderCareMode) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        user.setElderCareMode(elderCareMode ? 1 : 0);
        userMapper.updateById(user);
    }

    public PageResult<Map<String, Object>> listUsers(long pageNum, long pageSize, String keyword) {
        LambdaQueryWrapper<SysUser> qw = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like(SysUser::getUsername, keyword)
                    .or().like(SysUser::getRealName, keyword)
                    .or().like(SysUser::getPhone, keyword));
        }
        qw.orderByAsc(SysUser::getId);
        Page<SysUser> page = userMapper.selectPage(new Page<>(pageNum, pageSize), qw);

        List<Map<String, Object>> records = page.getRecords().stream().map(u -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", u.getId());
            m.put("username", u.getUsername());
            m.put("realName", u.getRealName());
            m.put("phone", MaskUtil.maskPhone(u.getPhone()));
            m.put("gridId", u.getGridId());
            m.put("status", u.getStatus());
            m.put("roles", getUserRoleCodes(u.getId()));
            m.put("createdAt", u.getCreatedAt());
            return m;
        }).toList();
        return PageResult.of(page.getTotal(), pageNum, pageSize, records);
    }

    @Transactional(rollbackFor = Exception.class)
    public SysUser createUser(String username, String password, String realName, String phone,
                              Long gridId, List<String> roleCodes) {
        SysUser u = new SysUser();
        u.setUsername(username);
        u.setPasswordHash(passwordEncoder.encode(password != null && !password.isBlank() ? password : "123456"));
        u.setRealName(realName);
        u.setPhone(phone);
        u.setGridId(gridId != null ? gridId : 1L);
        u.setElderCareMode(0);
        u.setStatus(1);
        userMapper.insert(u);

        assignRolesByCode(u.getId(), roleCodes);
        ensureTimeBankAccountForUser(u.getId());
        if (roleCodes != null && roleCodes.contains("ROLE_VOLUNTEER")) {
            ensureVolunteerProfile(u.getId(), u.getGridId());
        }
        return u;
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateUserRoles(Long userId, List<String> roleCodes) {
        SysUser u = userMapper.selectById(userId);
        if (u == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, userId));
        assignRolesByCode(userId, roleCodes);
        if (roleCodes != null && roleCodes.contains("ROLE_VOLUNTEER")) {
            ensureVolunteerProfile(userId, u.getGridId() != null ? u.getGridId() : 1L);
        }
    }

    public List<Map<String, Object>> listRolesWithPermissions() {
        List<SysRole> roles = roleMapper.selectList(new LambdaQueryWrapper<SysRole>().orderByAsc(SysRole::getId));
        List<SysRolePermission> rps = rolePermissionMapper.selectList(null);
        List<SysPermission> allPerms = permissionMapper.selectList(
                new LambdaQueryWrapper<SysPermission>().orderByAsc(SysPermission::getSortOrder));
        Map<Long, SysPermission> permMap = allPerms.stream().collect(Collectors.toMap(SysPermission::getId, p -> p));
        Map<Long, List<Long>> rpMap = rps.stream()
                .collect(Collectors.groupingBy(SysRolePermission::getRoleId,
                        Collectors.mapping(SysRolePermission::getPermissionId, Collectors.toList())));

        List<Map<String, Object>> res = new ArrayList<>();
        for (SysRole r : roles) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", r.getId());
            item.put("roleCode", r.getRoleCode());
            item.put("roleName", r.getRoleName());
            item.put("description", r.getDescription());
            List<Long> pids = rpMap.getOrDefault(r.getId(), List.of());
            item.put("permissionIds", pids);
            item.put("permissions", pids.stream().map(permMap::get).filter(Objects::nonNull).toList());
            res.add(item);
        }
        return res;
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateRolePermissions(Long roleId, List<Long> permissionIds) {
        rolePermissionMapper.delete(new LambdaQueryWrapper<SysRolePermission>().eq(SysRolePermission::getRoleId, roleId));
        if (permissionIds != null) {
            for (Long pid : permissionIds) {
                SysRolePermission rp = new SysRolePermission();
                rp.setRoleId(roleId);
                rp.setPermissionId(pid);
                rolePermissionMapper.insert(rp);
            }
        }
    }

    private void assignRolesByCode(Long userId, List<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return;
        }
        List<SysRole> roles = roleMapper.selectList(
                new LambdaQueryWrapper<SysRole>().in(SysRole::getRoleCode, roleCodes));
        for (SysRole role : roles) {
            SysUserRole ur = new SysUserRole();
            ur.setUserId(userId);
            ur.setRoleId(role.getId());
            userRoleMapper.insert(ur);
        }
    }

    private void ensureTimeBankAccountForUser(Long userId) {
        Long cnt = timeBankAccountMapper.selectCount(
                new LambdaQueryWrapper<TimeBankAccount>().eq(TimeBankAccount::getUserId, userId));
        if (cnt == 0) {
            TimeBankAccount acct = new TimeBankAccount();
            acct.setAccountNo("TB" + System.currentTimeMillis() + userId);
            acct.setUserId(userId);
            acct.setTimeCoinBalance(BigDecimal.ZERO);
            acct.setFrozenCoin(BigDecimal.ZERO);
            acct.setMonthlySubsidyBalance(BigDecimal.ZERO);
            acct.setFrozenSubsidy(BigDecimal.ZERO);
            acct.setTotalVolunteerHours(BigDecimal.ZERO);
            acct.setVersion(0);
            timeBankAccountMapper.insert(acct);
        }
    }

    private void ensureVolunteerProfile(Long userId, Long gridId) {
        Long cnt = volunteerProfileMapper.selectCount(
                new LambdaQueryWrapper<VolunteerProfile>().eq(VolunteerProfile::getUserId, userId));
        if (cnt == 0) {
            CommunityGrid g = gridMapper.selectById(gridId != null ? gridId : 1L);
            VolunteerProfile vp = new VolunteerProfile();
            vp.setUserId(userId);
            vp.setSkillTags("[\"COMPANION\",\"HOUSEKEEPING\"]");
            vp.setHomeGridId(g != null ? g.getId() : 1L);
            vp.setHomeLat(g != null ? g.getCenterLat() : new BigDecimal("23.354000"));
            vp.setHomeLng(g != null ? g.getCenterLng() : new BigDecimal("116.682000"));
            vp.setAvgRating(new BigDecimal("5.00"));
            vp.setCompletedOrderCount(0);
            vp.setActiveOrderCount(0);
            vp.setViolationCount(0);
            vp.setStarLevel(1);
            vp.setAvailableStatus(1);
            volunteerProfileMapper.insert(vp);
        }
    }

    public Set<String> getUserRoleCodes(Long userId) {
        List<SysUserRole> urs = userRoleMapper.selectList(
                new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, userId));
        if (urs.isEmpty()) {
            return new HashSet<>();
        }
        Set<Long> roleIds = urs.stream().map(SysUserRole::getRoleId).collect(Collectors.toSet());
        return roleMapper.selectBatchIds(roleIds).stream()
                .map(SysRole::getRoleCode).collect(Collectors.toSet());
    }

    public Set<String> getUserPermCodes(Long userId) {
        List<SysUserRole> urs = userRoleMapper.selectList(
                new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, userId));
        if (urs.isEmpty()) {
            return new HashSet<>();
        }
        Set<Long> roleIds = urs.stream().map(SysUserRole::getRoleId).collect(Collectors.toSet());
        List<SysRolePermission> rps = rolePermissionMapper.selectList(
                new LambdaQueryWrapper<SysRolePermission>().in(SysRolePermission::getRoleId, roleIds));
        if (rps.isEmpty()) {
            return new HashSet<>();
        }
        Set<Long> pids = rps.stream().map(SysRolePermission::getPermissionId).collect(Collectors.toSet());
        return permissionMapper.selectBatchIds(pids).stream()
                .map(SysPermission::getPermCode).collect(Collectors.toSet());
    }

    private Map<String, Object> buildUserInfo(SysUser user, Set<String> roles, Set<String> perms) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", user.getId());
        m.put("username", user.getUsername());
        m.put("realName", user.getRealName());
        m.put("phone", user.getPhone());
        m.put("gridId", user.getGridId());
        m.put("elderCareMode", user.getElderCareMode() != null && user.getElderCareMode() == 1);
        m.put("roles", roles);
        m.put("permissions", perms);
        return m;
    }
}
