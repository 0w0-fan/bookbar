package com.bookbar.pojo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

/** 阅读进度，对应 reading_progress 表。 */
@Data
public class ReadingProgress implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer id;
    private Integer userId;
    private Integer bookId;
    /** 最后阅读的章节 id */
    private Integer chapterId;
    /** 阅读百分比 0-100 */
    private BigDecimal percent;
    private Date updateTime;
}
