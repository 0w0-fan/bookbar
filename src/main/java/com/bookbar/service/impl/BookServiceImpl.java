package com.bookbar.service.impl;

import com.bookbar.mapper.BookCategoryMapper;
import com.bookbar.mapper.BookMapper;
import com.bookbar.mapper.BookTagMapper;
import com.bookbar.pojo.BookCategory;
import com.bookbar.pojo.BookTag;
import com.bookbar.service.BookService;
import com.bookbar.vo.BookVO;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.Collections;
import java.util.List;

/** 书籍业务实现。 */
@Service
public class BookServiceImpl implements BookService {

    @Resource
    private BookMapper bookMapper;
    @Resource
    private BookCategoryMapper bookCategoryMapper;
    @Resource
    private BookTagMapper bookTagMapper;

    @Override
    public PageInfo<BookVO> search(String keyword, Integer categoryId, Integer tagId,
                                   String author, int pageNum, int pageSize) {
        // 分页：PageHelper 只影响紧随其后的第一条查询（课程第 9 讲）
        PageHelper.startPage(pageNum, pageSize);
        List<BookVO> list = bookMapper.search(trimToNull(keyword), categoryId,
                tagId, trimToNull(author));
        return new PageInfo<>(list);
    }

    @Override
    public BookVO findById(Integer id) {
        return id == null ? null : bookMapper.findById(id);
    }

    @Override
    public List<BookVO> findLatest(int limit) {
        return bookMapper.findLatest(limit);
    }

    @Override
    public List<BookVO> findHot(int limit) {
        return bookMapper.findHot(limit);
    }

    @Override
    public List<BookVO> findRecommended(int limit) {
        return bookMapper.findRecommended(limit);
    }

    @Override
    public List<BookCategory> listCategories() {
        return bookCategoryMapper.findAll();
    }

    @Override
    public List<BookTag> listTags() {
        return bookTagMapper.findAll();
    }

    @Override
    public List<BookTag> listTagsOfBook(Integer bookId) {
        return bookId == null ? Collections.emptyList() : bookTagMapper.findByBookId(bookId);
    }

    @Override
    public void increaseHeat(Integer bookId) {
        if (bookId != null) {
            bookMapper.increaseHeat(bookId);
        }
    }

    @Override
    public int recalcHeat() {
        return bookMapper.recalcHeat();
    }

    /** 空串归一为 null，让动态 SQL 的 != '' 判断更直观。 */
    private String trimToNull(String s) {
        if (s == null) {
            return null;
        }
        s = s.trim();
        return s.isEmpty() ? null : s;
    }
}
