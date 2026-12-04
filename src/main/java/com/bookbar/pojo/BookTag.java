package com.bookbar.pojo;

import lombok.Data;

import java.io.Serializable;

/** 标签，对应 book_tag 表。 */
@Data
public class BookTag implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer id;
    private String name;
}
