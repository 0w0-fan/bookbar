package com.bookbar.service;

import com.bookbar.pojo.BookCategory;
import com.bookbar.pojo.BookTag;
import com.bookbar.vo.BookVO;
import com.github.pagehelper.PageInfo;

import java.util.List;

/** 书籍业务接口。 */
public interface BookService {

    /**
     * 多条件分页查询（任务书表 6 R03）。
     *
     * @param keyword    关键词（书名/简体名/作者）
     * @param categoryId 分类
     * @param tagId      标签
     * @param author     作者
     * @param pageNum    页码，从 1 开始；越界由 PageHelper 的 reasonable 兜底
     * @param pageSize   每页条数（默认 12）
     */
    PageInfo<BookVO> search(String keyword, Integer categoryId, Integer tagId,
                            String author, int pageNum, int pageSize);

    BookVO findById(Integer id);

    List<BookVO> findLatest(int limit);

    List<BookVO> findHot(int limit);

    List<BookVO> findRecommended(int limit);

    List<BookCategory> listCategories();

    List<BookTag> listTags();

    List<BookTag> listTagsOfBook(Integer bookId);

    /** 阅读 +1 热度（异步调用，见阶段 6）。 */
    void increaseHeat(Integer bookId);

    int recalcHeat();
}
