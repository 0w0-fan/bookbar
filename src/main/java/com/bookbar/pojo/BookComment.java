package com.bookbar.pojo;

import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/** 书评，对应 book_comment 表。 */
@Data
public class BookComment implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer id;
    private Integer userId;
    private Integer bookId;
    private String content;
    private Date createTime;
}
