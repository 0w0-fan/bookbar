package com.bookbar.mapper;

import com.bookbar.vo.BookVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 书架持久层。 */
public interface BookshelfMapper {

    /**
     * 加入书架（幂等）。
     *
     * <p>用 {@code INSERT IGNORE} 配合联合唯一键 (user_id, book_id)：
     * 重复加入不会报错，也不会产生第二行。比「先查再插」少一次往返，
     * 且并发下不会出现竞态（先查再插在两请求同时到达时会双双插入）。
     */
    int insertIgnore(@Param("userId") Integer userId, @Param("bookId") Integer bookId);

    /** 移出书架。 */
    int delete(@Param("userId") Integer userId, @Param("bookId") Integer bookId);

    /** 是否已收藏。 */
    int count(@Param("userId") Integer userId, @Param("bookId") Integer bookId);

    /** 我的书架（按加入时间倒序）。 */
    List<BookVO> listByUser(@Param("userId") Integer userId);
}
