package com.joker.llmprovider.admin.user;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;

@TableName("sys_user")
public class SysUser {
    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    @TableField("password_hash")
    private String passwordHash;

    @TableField("display_name")
    private String displayName;

    private String email;

    private UserStatus status;

    @TableField("is_root")
    private boolean root;

    @TableField("created_at")
    private Instant createdAt;

    @TableField("updated_at")
    private Instant updatedAt;

    @TableField(exist = false)
    private Set<SysRole> roles = new LinkedHashSet<>();

    public SysUser() {
    }

    public static SysUser root(String username, String passwordHash, SysRole rootRole) {
        Instant now = Instant.now();
        SysUser user = new SysUser();
        user.username = username;
        user.passwordHash = passwordHash;
        user.displayName = "Root";
        user.status = UserStatus.ENABLED;
        user.root = true;
        user.createdAt = now;
        user.updatedAt = now;
        user.roles.add(rootRole);
        return user;
    }

    public static SysUser regular(String username, String passwordHash, SysRole userRole) {
        Instant now = Instant.now();
        SysUser user = new SysUser();
        user.username = username;
        user.passwordHash = passwordHash;
        user.displayName = "User";
        user.status = UserStatus.ENABLED;
        user.root = false;
        user.createdAt = now;
        user.updatedAt = now;
        user.roles.add(userRole);
        return user;
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public boolean isRoot() {
        return root;
    }

    public Set<SysRole> getRoles() {
        return roles;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getEmail() {
        return email;
    }

    public UserStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public void setStatus(UserStatus status) {
        this.status = status;
    }

    public void setRoot(boolean root) {
        this.root = root;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public void setRoles(Set<SysRole> roles) {
        this.roles = roles;
    }
}
