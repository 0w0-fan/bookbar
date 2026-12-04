package com.bookbar.pojo;

import java.io.Serializable;
import java.util.Date;

/**
 * 用户实体，对应 sys_user 表。
 *
 * <p>注意：password 存的是 BCrypt 哈希（60 字符），任何时候都不存明文；
 * 该字段也不参与 toString，避免日志泄露。
 */
public class SysUser implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    private Integer id;

    /** 登录名，唯一 */
    private String username;

    /** BCrypt 哈希（$2a$10$ 开头，60 字符） */
    private String password;

    /** 昵称 */
    private String nickname;

    /** 邮箱（页面展示时脱敏） */
    private String email;

    /** 角色：ADMIN / VIP / USER（不带 ROLE_ 前缀，前缀在 UserDetailsService 拼） */
    private String role;

    /** 状态：0 禁用 / 1 正常 */
    private Integer status;

    /** 注册时间 */
    private Date createTime;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public Date getCreateTime() {
        return createTime;
    }

    public void setCreateTime(Date createTime) {
        this.createTime = createTime;
    }

    /** 有意省略 password，防止日志/页面意外输出哈希。 */
    @Override
    public String toString() {
        return "SysUser{id=" + id + ", username='" + username + "', nickname='" + nickname
                + "', email='" + email + "', role='" + role + "', status=" + status + '}';
    }
}
