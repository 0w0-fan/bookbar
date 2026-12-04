package com.bookbar.service.impl;

import com.bookbar.mapper.BookshelfMapper;
import com.bookbar.service.BookshelfService;
import com.bookbar.vo.BookVO;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.Collections;
import java.util.List;

/** 书架业务实现。 */
@Service
public class BookshelfServiceImpl implements BookshelfService {

    @Resource
    private BookshelfMapper bookshelfMapper;

    @Override
    public void add(Integer userId, Integer bookId) {
        if (userId == null || bookId == null) {
            throw new IllegalArgumentException("参数缺失");
        }
        // INSERT IGNORE + 联合唯一键：重复加入是「无操作」而不是报错
        bookshelfMapper.insertIgnore(userId, bookId);
    }

    @Override
    public void remove(Integer userId, Integer bookId) {
        if (userId == null || bookId == null) {
            return;
        }
        bookshelfMapper.delete(userId, bookId);
    }

    @Override
    public boolean contains(Integer userId, Integer bookId) {
        if (userId == null || bookId == null) {
            return false;
        }
        return bookshelfMapper.count(userId, bookId) > 0;
    }

    @Override
    public List<BookVO> list(Integer userId) {
        return userId == null ? Collections.emptyList() : bookshelfMapper.listByUser(userId);
    }
}
