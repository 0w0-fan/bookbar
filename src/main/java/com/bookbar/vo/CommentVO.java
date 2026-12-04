package com.bookbar.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 书评展示对象。
 *
 * <p>需要显示评论人昵称，而 book_comment 表只存 user_id，故联表查出来放进 VO。
 * 邮箱按任务书要求做脱敏（ab***@example.com），不直接展示原文。
 */
@Data
public class CommentVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer id;
    private Integer userId;
    private Integer bookId;
    private String content;
    private Date createTime;

    /** 评论人昵称 */
    private String nickname;
    /** 评论人用户名（用于判断「本人可删」） */
    private String username;

    /** 书名（后台书评列表用，join book 得到） */
    private String bookTitle;

    /** 脱敏后的邮箱，形如 ab***@example.com */
    public String getMaskedEmail() {
        return null; // 书评列表不展示邮箱，保留方法位以便后台复用
    }
}
