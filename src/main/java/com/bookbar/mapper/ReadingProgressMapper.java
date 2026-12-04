package com.bookbar.mapper;

import com.bookbar.pojo.ReadingProgress;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;

/** 阅读进度持久层。 */
public interface ReadingProgressMapper {

    /**
     * 保存进度（upsert）。
     *
     * <p>依赖联合唯一键 uk_user_book(user_id, book_id)：
     * 有则更新、无则插入，一条 SQL 完成，不需要先查再判断。
     */
    int upsert(@Param("userId") Integer userId,
               @Param("bookId") Integer bookId,
               @Param("chapterId") Integer chapterId,
               @Param("percent") BigDecimal percent);

    /** 取某用户在某本书上的进度。 */
    ReadingProgress findByUserAndBook(@Param("userId") Integer userId,
                                      @Param("bookId") Integer bookId);
}
