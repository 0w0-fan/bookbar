package com.bookbar.mapper;

import com.bookbar.pojo.BookChapter;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 章节持久层。 */
public interface BookChapterMapper {

    /**
     * 目录列表：<b>只查 id/title 等轻字段，绝不带 content</b>。
     * LONGTEXT 一次全查会撑爆内存（任务文档 8.9）。
     */
    List<BookChapter> listByBookId(@Param("bookId") Integer bookId);

    /** 单章正文（只查一章，含 content）。 */
    BookChapter findContentById(@Param("id") Integer id);

    /** 按 bookId + chapterNo 取章（用于定位当前章序号）。 */
    BookChapter findByBookAndNo(@Param("bookId") Integer bookId,
                                @Param("chapterNo") Integer chapterNo);

    /** 上一章：序号小于当前的最大一章。 */
    BookChapter findPrev(@Param("bookId") Integer bookId,
                         @Param("chapterNo") Integer chapterNo);

    /** 下一章：序号大于当前的最小一章。 */
    BookChapter findNext(@Param("bookId") Integer bookId,
                         @Param("chapterNo") Integer chapterNo);

    /** 该书章节总数。 */
    int countByBookId(@Param("bookId") Integer bookId);
}
