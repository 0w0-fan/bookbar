package com.bookbar.vo;

import com.bookbar.pojo.BookChapter;
import lombok.Data;

import java.io.Serializable;

/**
 * 阅读器页面数据。
 *
 * <p>把「当前章 + 上/下一章 + 是否被锁」打包传回前端，
 * 避免模板里做多段判断。
 */
@Data
public class ReaderVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private BookVO book;
    /** 当前章（含正文）；被锁时 content 为 null */
    private BookChapter chapter;
    private BookChapter prev;
    private BookChapter next;

    /** 当前章序号（从 1 开始） */
    private Integer chapterNo;
    /** 全书章节总数 */
    private Integer totalChapters;

    /**
     * 是否因权限不足被锁。
     * true 时页面显示「该章节需要 VIP」，且<b>不会把正文传进模板</b>。
     */
    private boolean locked;

    /** 免费可读章节数（USER 与访客可读前 N 章） */
    private int freeLimit;
}
