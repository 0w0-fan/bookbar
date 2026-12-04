package com.bookbar.service.impl;

import com.bookbar.mapper.BookCommentMapper;
import com.bookbar.mapper.SysUserMapper;
import com.bookbar.pojo.BookComment;
import com.bookbar.pojo.SysUser;
import com.bookbar.service.CommentService;
import com.bookbar.vo.CommentVO;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.Collections;
import java.util.List;

/** 书评业务实现。 */
@Service
public class CommentServiceImpl implements CommentService {

    /** 书评长度上限，与 book_comment.content VARCHAR(1000) 对应 */
    private static final int MAX_LENGTH = 1000;

    @Resource
    private BookCommentMapper bookCommentMapper;
    @Resource
    private SysUserMapper sysUserMapper;

    @Override
    public List<CommentVO> listByBook(Integer bookId) {
        return bookId == null ? Collections.emptyList()
                : bookCommentMapper.listByBookId(bookId);
    }

    @Override
    public CommentVO publish(Integer userId, Integer bookId, String content) {
        if (userId == null || bookId == null) {
            throw new IllegalArgumentException("参数缺失");
        }
        if (content == null || content.trim().isEmpty()) {
            throw new IllegalArgumentException("书评内容不能为空");
        }
        String text = content.trim();
        if (text.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("书评最多 " + MAX_LENGTH + " 字");
        }

        BookComment comment = new BookComment();
        comment.setUserId(userId);
        comment.setBookId(bookId);
        comment.setContent(text);
        bookCommentMapper.insert(comment);

        // 组装返回值，前端可立即渲染，不必刷新整页
        CommentVO vo = new CommentVO();
        vo.setId(comment.getId());
        vo.setUserId(userId);
        vo.setBookId(bookId);
        vo.setContent(text);
        SysUser user = sysUserMapper.findById(userId);
        if (user != null) {
            vo.setNickname(user.getNickname());
            vo.setUsername(user.getUsername());
        }
        return vo;
    }

    @Override
    public boolean delete(Integer commentId, Integer operatorUserId, boolean isAdmin) {
        if (commentId == null || operatorUserId == null) {
            return false;
        }
        BookComment comment = bookCommentMapper.findById(commentId);
        if (comment == null) {
            return false;
        }
        // 权限：本人 或 ADMIN
        if (!isAdmin && !operatorUserId.equals(comment.getUserId())) {
            return false;
        }
        return bookCommentMapper.deleteById(commentId) > 0;
    }

    @Override
    public int countByBook(Integer bookId) {
        return bookId == null ? 0 : bookCommentMapper.countByBookId(bookId);
    }
}
