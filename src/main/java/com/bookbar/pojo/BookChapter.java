package com.bookbar.pojo;

import lombok.Data;

import java.io.Serializable;

/**
 * 章节实体，对应 book_chapter 表。
 *
 * <p><b>重要</b>：列表/目录查询时<b>绝不</b>带出 content 字段
 * （任务文档 8.9：LONGTEXT 一次全查会撑爆内存）。{@link #content} 只在
 * 单章阅读时由独立的 SQL 查出。
 */
@Data
public class BookChapter implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer id;
    private Integer bookId;
    /** 卷名，无卷为空串 */
    private String volume;
    /** 章节序号，从 1 开始 */
    private Integer chapterNo;
    private String title;
    /** 正文（繁体原文）。列表查询时为 null。 */
    private String content;
    /** 本章字数 */
    private Integer wordCount;
}
