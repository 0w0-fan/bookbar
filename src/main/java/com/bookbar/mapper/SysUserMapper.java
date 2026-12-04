package com.bookbar.mapper;

import com.bookbar.pojo.SysUser;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 用户表持久层。
 *
 * <p>Mapper 接口由启动类 @MapperScan("com.bookbar.mapper") 统一扫描，无需逐个 @Mapper。
 */
public interface SysUserMapper {

    /** 按登录名查用户（含密码哈希，供认证使用）。 */
    SysUser findByUsername(@Param("username") String username);

    /** 按主键查用户。 */
    SysUser findById(@Param("id") Integer id);

    /** 登录名是否已存在。 */
    int countByUsername(@Param("username") String username);

    /** 新增用户，回填自增主键。 */
    int insert(SysUser user);

    /** 用户列表（后台用）。 */
    List<SysUser> findAll();

    // ==================== 后台管理 ====================
    /** 按关键词分页查询用户（用户名/昵称模糊）。 */
    List<SysUser> adminSearch(@Param("keyword") String keyword);

    /** 改角色与状态（管理员不能改自己的角色，Service 层拦）。 */
    int updateRoleAndStatus(@Param("id") Integer id,
                            @Param("role") String role,
                            @Param("status") Integer status);

    int deleteById(@Param("id") Integer id);
}
