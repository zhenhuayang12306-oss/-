package com.eldercare.security;

import lombok.Data;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * 当前登录用户安全主体（支持多角色复合身份）
 */
@Data
public class LoginUser implements UserDetails {
    private Long userId;
    private String username;
    private String realName;
    private Long gridId;
    private String tokenJti;
    private Set<String> roles;
    private Set<String> permissions;

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        List<GrantedAuthority> list = new ArrayList<>();
        if (roles != null) {
            roles.forEach(r -> list.add(new SimpleGrantedAuthority(r)));
        }
        if (permissions != null) {
            permissions.forEach(p -> list.add(new SimpleGrantedAuthority(p)));
        }
        return list;
    }

    @Override
    public String getPassword() {
        return "";
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }

    public boolean hasRole(String roleCode) {
        return roles != null && roles.contains(roleCode);
    }
}
