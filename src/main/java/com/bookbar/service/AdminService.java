package com.bookbar.service;

import com.bookbar.pojo.*;
import com.bookbar.vo.BookVO;
import com.bookbar.vo.CommentVO;
import com.github.pagehelper.PageInfo;

import java.util.List;

/**
 * 后台管理业务接口。
 *
 * <p>集中 6 个模块（书/章节/用户/分类/标签/书评）的管理操作。
 * 与前台 Service 分开的原因：后台要看到下架书、要能改状态、要能删数据，
 * 这些能力不该暴露给前台调用链。
 */
public interface AdminService {

    // ---------------- 书籍 ----------------
    PageInfo<BookVO> searchBooks(String keyword, Integer categoryId, Integer status,
                                 int pageNum, int pageSize);

    Book findBook(Integer id);

    void createBook(Book book);

    void updateBook(Book book);

    void deleteBook(Integer id);

    // ---------------- 章节 ----------------
    List<BookChapter> listChapters(Integer bookId);

    BookChapter findChapter(Integer id);

    void createChapter(BookChapter chapter);

    void updateChapter(BookChapter chapter);

    void deleteChapter(Integer id);

    // ---------------- 用户 ----------------
    PageInfo<SysUser> searchUsers(String keyword, int pageNum, int pageSize);

    /**
     * 改角色与状态。
     *
     * @param operatorId 当前操作者 id，用于阻止管理员把自己降权/禁用（否则会把自己锁在门外）
     */
    void updateUserRoleStatus(Integer targetId, String role, Integer status, Integer operatorId);

    void deleteUser(Integer targetId, Integer operatorId);

    // ---------------- 分类 ----------------
    List<BookCategory> listCategories();

    BookCategory findCategory(Integer id);

    void saveCategory(BookCategory category);

    void deleteCategory(Integer id);

    // ---------------- 标签 ----------------
    List<BookTag> listTags();

    BookTag findTag(Integer id);

    void saveTag(BookTag tag);

    void deleteTag(Integer id);

    // ---------------- 书评 ----------------
    PageInfo<CommentVO> searchComments(String keyword, int pageNum, int pageSize);

    void deleteComment(Integer id);
}
