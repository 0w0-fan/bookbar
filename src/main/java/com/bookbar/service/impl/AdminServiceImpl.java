package com.bookbar.service.impl;

import com.bookbar.mapper.*;
import com.bookbar.pojo.*;
import com.bookbar.service.AdminService;
import com.bookbar.vo.BookVO;
import com.bookbar.vo.CommentVO;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.List;

/** 后台管理业务实现。 */
@Service
public class AdminServiceImpl implements AdminService {

    private static final Logger log = LoggerFactory.getLogger(AdminServiceImpl.class);

    @Resource private BookMapper bookMapper;
    @Resource private BookChapterMapper chapterMapper;
    @Resource private BookCategoryMapper categoryMapper;
    @Resource private BookTagMapper tagMapper;
    @Resource private SysUserMapper userMapper;
    @Resource private BookCommentMapper commentMapper;

    // ==================== 书籍 ====================

    @Override
    public PageInfo<BookVO> searchBooks(String keyword, Integer categoryId, Integer status,
                                        int pageNum, int pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        return new PageInfo<>(bookMapper.adminSearch(trim(keyword), categoryId, status));
    }

    @Override
    public Book findBook(Integer id) {
        return id == null ? null : bookMapper.findEntityById(id);
    }

    @Override
    @Transactional
    public void createBook(Book book) {
        validateBook(book, true);
        // 未填简体名时用繁体名兜底，保证搜索可用
        if (isBlank(book.getTitleSimple())) {
            book.setTitleSimple(book.getTitle());
        }
        if (book.getStatus() == null) {
            book.setStatus(1);
        }
        if (book.getHeat() == null) {
            book.setHeat(0);
        }
        if (book.getWordCount() == null) {
            book.setWordCount(0);
        }
        book.setChapterCount(0);
        bookMapper.insert(book);
        log.info("后台新增书籍：id={}, title={}", book.getId(), book.getTitle());
    }

    @Override
    @Transactional
    public void updateBook(Book book) {
        if (book.getId() == null) {
            throw new IllegalArgumentException("缺少书籍 id");
        }
        validateBook(book, false);
        bookMapper.update(book);
        log.info("后台修改书籍：id={}", book.getId());
    }

    @Override
    @Transactional
    public void deleteBook(Integer id) {
        if (id == null) {
            throw new IllegalArgumentException("缺少书籍 id");
        }
        bookMapper.deleteById(id);
        log.info("后台删除书籍：id={}（章节/书架/进度/书评由外键级联清理）", id);
    }

    private void validateBook(Book book, boolean requireTitle) {
        if (requireTitle && isBlank(book.getTitle())) {
            throw new IllegalArgumentException("书名不能为空");
        }
        if (book.getTitle() != null && book.getTitle().length() > 200) {
            throw new IllegalArgumentException("书名最多 200 字");
        }
        if (book.getStatus() != null && (book.getStatus() < 0 || book.getStatus() > 2)) {
            throw new IllegalArgumentException("状态只能是 0 下架 / 1 连载 / 2 完结");
        }
    }

    // ==================== 章节 ====================

    @Override
    public List<BookChapter> listChapters(Integer bookId) {
        return bookId == null ? java.util.Collections.emptyList()
                : chapterMapper.listByBookId(bookId);
    }

    @Override
    public BookChapter findChapter(Integer id) {
        return id == null ? null : chapterMapper.findContentById(id);
    }

    @Override
    @Transactional
    public void createChapter(BookChapter chapter) {
        if (chapter.getBookId() == null) {
            throw new IllegalArgumentException("缺少书籍 id");
        }
        if (isBlank(chapter.getTitle())) {
            throw new IllegalArgumentException("章节标题不能为空");
        }
        if (chapter.getChapterNo() == null) {
            Integer max = chapterMapper.maxChapterNo(chapter.getBookId());
            chapter.setChapterNo(max == null ? 1 : max + 1);
        }
        if (chapter.getVolume() == null) {
            chapter.setVolume("");
        }
        // 字数由正文长度推算，避免手填与正文不一致
        chapter.setWordCount(countHanzi(chapter.getContent()));
        chapterMapper.insert(chapter);
        log.info("后台新增章节：bookId={}, no={}, title={}",
                chapter.getBookId(), chapter.getChapterNo(), chapter.getTitle());
    }

    @Override
    @Transactional
    public void updateChapter(BookChapter chapter) {
        if (chapter.getId() == null) {
            throw new IllegalArgumentException("缺少章节 id");
        }
        if (chapter.getContent() != null) {
            chapter.setWordCount(countHanzi(chapter.getContent()));
        }
        chapterMapper.update(chapter);
        log.info("后台修改章节：id={}", chapter.getId());
    }

    @Override
    @Transactional
    public void deleteChapter(Integer id) {
        chapterMapper.deleteById(id);
        log.info("后台删除章节：id={}", id);
    }

    // ==================== 用户 ====================

    @Override
    public PageInfo<SysUser> searchUsers(String keyword, int pageNum, int pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        return new PageInfo<>(userMapper.adminSearch(trim(keyword)));
    }

    @Override
    @Transactional
    public void updateUserRoleStatus(Integer targetId, String role, Integer status,
                                     Integer operatorId) {
        if (targetId == null) {
            throw new IllegalArgumentException("缺少用户 id");
        }
        // 防止管理员把自己降权或禁用：否则刷新后自己就进不了后台
        if (targetId.equals(operatorId)) {
            throw new IllegalArgumentException("不能修改自己的角色或状态");
        }
        if (role == null || !("ADMIN".equals(role) || "VIP".equals(role) || "USER".equals(role))) {
            throw new IllegalArgumentException("角色只能是 ADMIN / VIP / USER");
        }
        if (status == null || (status != 0 && status != 1)) {
            throw new IllegalArgumentException("状态只能是 0 禁用 / 1 正常");
        }
        userMapper.updateRoleAndStatus(targetId, role, status);
        log.info("后台修改用户：targetId={}, role={}, status={}", targetId, role, status);
    }

    @Override
    @Transactional
    public void deleteUser(Integer targetId, Integer operatorId) {
        if (targetId == null) {
            throw new IllegalArgumentException("缺少用户 id");
        }
        if (targetId.equals(operatorId)) {
            throw new IllegalArgumentException("不能删除自己");
        }
        userMapper.deleteById(targetId);
        log.info("后台删除用户：id={}", targetId);
    }

    // ==================== 分类 ====================

    @Override
    public List<BookCategory> listCategories() {
        return categoryMapper.findAll();
    }

    @Override
    public BookCategory findCategory(Integer id) {
        return id == null ? null : categoryMapper.findById(id);
    }

    @Override
    @Transactional
    public void saveCategory(BookCategory category) {
        if (isBlank(category.getName())) {
            throw new IllegalArgumentException("分类名不能为空");
        }
        if (category.getSortOrder() == null) {
            category.setSortOrder(0);
        }
        if (category.getId() == null) {
            categoryMapper.insert(category);
        } else {
            categoryMapper.update(category);
        }
    }

    @Override
    @Transactional
    public void deleteCategory(Integer id) {
        categoryMapper.deleteById(id);
    }

    // ==================== 标签 ====================

    @Override
    public List<BookTag> listTags() {
        return tagMapper.findAll();
    }

    @Override
    public BookTag findTag(Integer id) {
        return id == null ? null : tagMapper.findById(id);
    }

    @Override
    @Transactional
    public void saveTag(BookTag tag) {
        if (isBlank(tag.getName())) {
            throw new IllegalArgumentException("标签名不能为空");
        }
        if (tag.getId() == null) {
            tagMapper.insert(tag);
        } else {
            tagMapper.update(tag);
        }
    }

    @Override
    @Transactional
    public void deleteTag(Integer id) {
        tagMapper.deleteById(id);
    }

    // ==================== 书评 ====================

    @Override
    public PageInfo<CommentVO> searchComments(String keyword, int pageNum, int pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        return new PageInfo<>(commentMapper.adminList(trim(keyword)));
    }

    @Override
    @Transactional
    public void deleteComment(Integer id) {
        commentMapper.deleteById(id);
        log.info("后台删除书评：id={}", id);
    }

    // ==================== 工具 ====================

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private String trim(String s) {
        if (s == null) {
            return null;
        }
        s = s.trim();
        return s.isEmpty() ? null : s;
    }

    /** 统计正文汉字数（与爬虫侧口径一致）。 */
    private int countHanzi(String text) {
        if (text == null) {
            return 0;
        }
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '\u4e00' && c <= '\u9fff') {
                count++;
            }
        }
        return count;
    }
}
