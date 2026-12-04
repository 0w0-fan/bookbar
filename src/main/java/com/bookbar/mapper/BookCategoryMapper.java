package com.bookbar.mapper;

import com.bookbar.pojo.BookCategory;

import java.util.List;

/** 分类持久层。 */
public interface BookCategoryMapper {

    /** 全部分类，按 sort_order 升序（筛选下拉框用）。 */
    List<BookCategory> findAll();

    // ==================== 后台管理 ====================
    BookCategory findById(Integer id);

    int insert(BookCategory category);

    int update(BookCategory category);

    int deleteById(Integer id);
}
