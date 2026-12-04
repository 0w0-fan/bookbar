package com.bookbar.service;

import com.bookbar.vo.BookVO;

import java.util.List;

/** 书架业务接口。 */
public interface BookshelfService {

    /** 加入书架（幂等：重复加入不报错、不产生第二行）。 */
    void add(Integer userId, Integer bookId);

    /** 移出书架。 */
    void remove(Integer userId, Integer bookId);

    /** 是否已收藏。 */
    boolean contains(Integer userId, Integer bookId);

    /** 我的书架。 */
    List<BookVO> list(Integer userId);
}
