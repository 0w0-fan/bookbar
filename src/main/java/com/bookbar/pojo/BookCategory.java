package com.bookbar.pojo;

import lombok.Data;

import java.io.Serializable;

/** 分类，对应 book_category 表。 */
@Data
public class BookCategory implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer id;
    private String name;
    private Integer sortOrder;
}
