package com.bookbar.mapper;

import com.bookbar.pojo.BookTag;

import java.util.List;

/** 标签持久层。 */
public interface BookTagMapper {

    /** 全部标签。 */
    List<BookTag> findAll();

    /** 某本书的标签。 */
    List<BookTag> findByBookId(Integer bookId);
}
