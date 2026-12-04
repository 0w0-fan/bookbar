package com.bookbar.service.impl;

import com.bookbar.mapper.SysUserMapper;
import com.bookbar.pojo.SysUser;
import com.bookbar.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.regex.Pattern;

/**
 * 用户业务实现。
 */
@Service
public class UserServiceImpl implements UserService {

    private static final Logger log = LoggerFactory.getLogger(UserServiceImpl.class);

    /** 用户名规则：3-20 位字母、数字、下划线 */
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_]{3,20}$");

    /** 邮箱规则（宽松校验，只挡明显错误） */
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    @Resource
    private SysUserMapper sysUserMapper;

    @Resource
    private PasswordEncoder passwordEncoder;

    @Override
    public SysUser findByUsername(String username) {
        if (username == null || username.trim().isEmpty()) {
            return null;
        }
        return sysUserMapper.findByUsername(username.trim());
    }

    @Override
    public SysUser findById(Integer id) {
        return id == null ? null : sysUserMapper.findById(id);
    }

    @Override
    @Transactional
    public SysUser register(String username, String rawPassword, String nickname, String email) {
        // ---- 参数校验（表 6 R06：入参非空与范围校验）----
        if (username == null || !USERNAME_PATTERN.matcher(username.trim()).matches()) {
            throw new IllegalArgumentException("用户名需为 3-20 位字母、数字或下划线");
        }
        if (rawPassword == null || rawPassword.length() < 6 || rawPassword.length() > 32) {
            throw new IllegalArgumentException("密码长度需为 6-32 位");
        }
        if (email != null && !email.trim().isEmpty()
                && !EMAIL_PATTERN.matcher(email.trim()).matches()) {
            throw new IllegalArgumentException("邮箱格式不正确");
        }

        username = username.trim();
        if (sysUserMapper.countByUsername(username) > 0) {
            throw new IllegalArgumentException("用户名已被占用");
        }

        SysUser user = new SysUser();
        user.setUsername(username);
        // 关键：入库前 BCrypt 编码，数据库不出现明文
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setNickname(nickname == null || nickname.trim().isEmpty()
                ? username : nickname.trim());
        user.setEmail(email == null || email.trim().isEmpty() ? null : email.trim());
        user.setRole("USER");   // 注册一律为普通用户，角色只能由管理员提升
        user.setStatus(1);

        sysUserMapper.insert(user);

        // 日志只记用户名与角色，绝不记录口令或哈希
        log.info("新用户注册成功：username={}, role={}, id={}",
                user.getUsername(), user.getRole(), user.getId());
        return user;
    }

    @Override
    public boolean checkPassword(String username, String rawPassword) {
        SysUser user = findByUsername(username);
        if (user == null || user.getPassword() == null || rawPassword == null) {
            return false;
        }
        return passwordEncoder.matches(rawPassword, user.getPassword());
    }
}
