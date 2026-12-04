package com.bookbar.pojo;

import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 书籍实体，对应 book 表。
 *
 * <p>title 存繁体原文，title_simple 存简体（任务文档 8.4），
 * 搜索时两个字段都匹配，展示优先用简体。
 */
@Data
public class Book implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer id;
    /** 书名（繁体原文） */
    private String title;
    /** 书名（简体，检索与展示用） */
    private String titleSimple;
    /** 作者（简体） */
    private String author;
    /** 封面地址；为空时前端用 CSS 生成占位封面 */
    private String coverUrl;
    /** 简介（保留繁体原文） */
    private String intro;
    /** 总字数 */
    private Integer wordCount;
    /** 章节数（只统计真正入库的章节） */
    private Integer chapterCount;
    /** 0 下架/草稿，1 连载，2 完结 */
    private Integer status;
    /** 热度 */
    private Integer heat;
    /** 分类 id */
    private Integer categoryId;
    /** 数据来源链接 */
    private String sourceUrl;
    private Date createTime;
}
