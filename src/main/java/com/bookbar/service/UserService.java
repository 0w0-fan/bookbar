package com.bookbar.service;

import com.bookbar.pojo.SysUser;

/**
 * 用户业务接口。
 */
public interface UserService {

    /**
     * 按登录名查用户。
     *
     * @return 查不到返回 null
     */
    SysUser findByUsername(String username);

    SysUser findById(Integer id);

    /**
     * 注册新用户。
     *
     * <p>密码在写入数据库前用 BCrypt 编码（cost=10，产出 60 字符哈希），
     * 数据库里永远不出现明文。
     *
     * @throws IllegalArgumentException 参数不合法或用户名已存在
     */
    SysUser register(String username, String rawPassword, String nickname, String email);

    /**
     * 校验原始口令与数据库哈希是否匹配。
     *
     * @return 匹配返回 true；用户不存在或密码错误返回 false
     */
    boolean checkPassword(String username, String rawPassword);
}
