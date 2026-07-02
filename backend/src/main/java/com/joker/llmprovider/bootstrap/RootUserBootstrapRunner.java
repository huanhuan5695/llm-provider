package com.joker.llmprovider.bootstrap;

import com.joker.llmprovider.admin.user.SysRole;
import com.joker.llmprovider.admin.user.SysRoleMapper;
import com.joker.llmprovider.admin.user.SysUser;
import com.joker.llmprovider.admin.user.SysUserMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class RootUserBootstrapRunner implements CommandLineRunner {
    private final RootBootstrapProperties properties;
    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final PasswordEncoder passwordEncoder;

    public RootUserBootstrapRunner(
        RootBootstrapProperties properties,
        SysUserMapper userMapper,
        SysRoleMapper roleMapper,
        PasswordEncoder passwordEncoder
    ) {
        this.properties = properties;
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        SysRole rootRole = ensureRole("ROOT", "Root");
        ensureRole("ADMIN", "Admin");
        SysRole userRole = ensureRole("USER", "User");

        if (userMapper.countRootUsers() == 0) {
            SysUser rootUser = SysUser.root(
                properties.rootUsername(),
                passwordEncoder.encode(properties.rootPassword()),
                rootRole
            );
            userMapper.insert(rootUser);
            userMapper.insertUserRole(rootUser.getId(), rootRole.getId());
        }

        if (userMapper.countUsersByUsername("user") == 0) {
            SysUser defaultUser = SysUser.regular(
                "user",
                passwordEncoder.encode("ChangeMe123!"),
                userRole
            );
            userMapper.insert(defaultUser);
            userMapper.insertUserRole(defaultUser.getId(), userRole.getId());
        }
    }

    private SysRole ensureRole(String code, String name) {
        SysRole existing = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>().eq(SysRole::getCode, code));
        if (existing != null) {
            return existing;
        }
        SysRole role = new SysRole(code, name);
        roleMapper.insert(role);
        return role;
    }
}
