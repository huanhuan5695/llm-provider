package com.joker.llmprovider.admin.user;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {
    @Select("select count(1) from sys_user where is_root = true")
    long countRootUsers();

    @Select("select count(1) from sys_user where username = #{username}")
    long countUsersByUsername(@Param("username") String username);

    @Insert("insert into sys_user_role (user_id, role_id) values (#{userId}, #{roleId})")
    void insertUserRole(@Param("userId") Long userId, @Param("roleId") Long roleId);
}
