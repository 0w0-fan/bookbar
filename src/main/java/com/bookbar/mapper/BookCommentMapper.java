package com.bookbar.mapper;

import com.bookbar.pojo.BookComment;
import com.bookbar.vo.CommentVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 书评持久层。 */
public interface BookCommentMapper {

    /** 某本书的书评列表（联表取昵称），按时间倒序。 */
    List<CommentVO> listByBookId(@Param("bookId") Integer bookId);

    /** 按主键查（删除前校验归属用）。 */
    BookComment findById(@Param("id") Integer id);

    /** 发表书评。 */
    int insert(BookComment comment);

    /** 删除书评。 */
    int deleteById(@Param("id") Integer id);

    /** 某本书的书评数。 */
    int countByBookId(@Param("bookId") Integer bookId);

    // ==================== 后台管理 ====================
    /** 全站书评（联表取昵称与书名），后台审核用。 */
    List<CommentVO> adminList(@Param("keyword") String keyword);
}
