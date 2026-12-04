package com.bookbar.service;

import com.bookbar.vo.CommentVO;

import java.util.List;

/** 书评业务接口。 */
public interface CommentService {

    /** 某本书的书评列表。 */
    List<CommentVO> listByBook(Integer bookId);

    /**
     * 发表书评。
     *
     * @throws IllegalArgumentException 内容为空或超长
     */
    CommentVO publish(Integer userId, Integer bookId, String content);

    /**
     * 删除书评。
     *
     * <p>只有「本人」或 ADMIN 可以删（接口 #20 的权限规则）。
     *
     * @return 删除成功 true；无权限或不存在 false
     */
    boolean delete(Integer commentId, Integer operatorUserId, boolean isAdmin);

    int countByBook(Integer bookId);
}
