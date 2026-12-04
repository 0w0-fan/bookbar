package com.bookbar.controller;

import com.bookbar.common.LoginUserHelper;
import com.bookbar.pojo.BookChapter;
import com.bookbar.service.*;
import com.bookbar.vo.BookVO;
import com.bookbar.vo.ReaderVO;
import com.github.pagehelper.PageInfo;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import javax.annotation.Resource;
import java.util.List;

/**
 * 前台书籍控制器：列表、详情、目录、阅读器、搜索。
 *
 * <p>这几个页面都是公开的（接口表 #7–#11），但阅读器内部有章节级权限：
 * USER 与访客只能读前 3 章，VIP/ADMIN 读全部。
 */
@Controller
public class BookController {

    /** 每页条数（任务文档第 10 节默认值 6） */
    private static final int PAGE_SIZE = 12;

    @Resource
    private BookService bookService;
    @Resource
    private ChapterService chapterService;
    @Resource
    private CommentService commentService;
    @Resource
    private BookshelfService bookshelfService;
    @Resource
    private ReadingProgressService progressService;
    @Resource
    private LoginUserHelper loginUserHelper;

    /**
     * 接口 #7：GET /books 列表 + 分页 + 多条件筛选。
     *
     * <p>条件：keyword / categoryId / tagId / author，可任意组合（任务书表 6 R03）。
     * 所有条件名回填到 model，页面的输入框与下拉框据此回显 ——
     * 这是「翻页后条件不丢失」的实现方式：分页链接里把所有条件原样带上。
     */
    @GetMapping("/books")
    public String list(@RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
                       @RequestParam(value = "keyword", required = false) String keyword,
                       @RequestParam(value = "categoryId", required = false) Integer categoryId,
                       @RequestParam(value = "tagId", required = false) Integer tagId,
                       @RequestParam(value = "author", required = false) String author,
                       Model model) {
        if (pageNum < 1) {
            pageNum = 1;
        }
        PageInfo<BookVO> page = bookService.search(keyword, categoryId, tagId, author,
                pageNum, PAGE_SIZE);

        model.addAttribute("page", page);
        model.addAttribute("books", page.getList());
        // 回显用
        model.addAttribute("keyword", keyword);
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("tagId", tagId);
        model.addAttribute("author", author);
        model.addAttribute("categories", bookService.listCategories());
        model.addAttribute("tags", bookService.listTags());
        model.addAttribute("total", page.getTotal());
        model.addAttribute("pageNum", page.getPageNum());
        model.addAttribute("pages", page.getPages());
        return "book/list";
    }

    /** 接口 #11：GET /search 搜索（等价 /books?keyword=，保留独立入口）。 */
    @GetMapping("/search")
    public String search(@RequestParam(value = "keyword", required = false) String keyword,
                         @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
                         Model model) {
        return list(pageNum, keyword, null, null, null, model);
    }

    /** 接口 #8：GET /books/{id} 详情。 */
    @GetMapping("/books/{id}")
    public String detail(@PathVariable("id") Integer id,
                         Authentication authentication,
                         Model model) {
        BookVO book = bookService.findById(id);
        if (book == null || (book.getStatus() != null && book.getStatus() == 0)) {
            return "redirect:/books";
        }
        model.addAttribute("book", book);
        // 目录可能很长（如紅樓夢 120 回），详情页只显示前 12 条 + 「查看全部」
        List<BookChapter> chapters = chapterService.listChapters(id);
        model.addAttribute("chapters", chapters.size() > 12 ? chapters.subList(0, 12) : chapters);
        model.addAttribute("chapterTotal", chapters.size());
        model.addAttribute("tagsOfBook", bookService.listTagsOfBook(id));
        model.addAttribute("comments", commentService.listByBook(id));

        Integer userId = loginUserHelper.getCurrentUserId(authentication);
        model.addAttribute("inBookshelf", bookshelfService.contains(userId, id));
        model.addAttribute("canReadAll", chapterService.canReadAll(authentication));
        model.addAttribute("freeLimit", ChapterService.FREE_CHAPTER_LIMIT);
        // 有进度则显示「继续阅读」
        if (userId != null) {
            model.addAttribute("progress", progressService.get(userId, id));
        }
        return "book/detail";
    }

    /** 接口 #9：GET /books/{id}/chapters 章节目录（全部）。 */
    @GetMapping("/books/{id}/chapters")
    public String chapters(@PathVariable("id") Integer id,
                           Authentication authentication,
                           Model model) {
        BookVO book = bookService.findById(id);
        if (book == null) {
            return "redirect:/books";
        }
        List<BookChapter> chapters = chapterService.listChapters(id);
        model.addAttribute("book", book);
        model.addAttribute("chapters", chapters);
        model.addAttribute("chapterTotal", chapters.size());
        model.addAttribute("canReadAll", chapterService.canReadAll(authentication));
        model.addAttribute("freeLimit", ChapterService.FREE_CHAPTER_LIMIT);
        return "book/chapters";
    }

    /** 接口 #10：GET /books/{id}/read/{chapterId} 阅读器。 */
    @GetMapping("/books/{id}/read/{chapterId}")
    public String read(@PathVariable("id") Integer id,
                       @PathVariable("chapterId") Integer chapterId,
                       Authentication authentication,
                       Model model) {
        ReaderVO reader = chapterService.readChapter(id, chapterId, authentication);
        if (reader == null) {
            return "redirect:/books/" + id + "/chapters";
        }
        model.addAttribute("reader", reader);
        model.addAttribute("book", reader.getBook());

        Integer userId = loginUserHelper.getCurrentUserId(authentication);
        if (userId != null) {
            // 记进度用：百分比按章序号估算，读完这章即 (no / total)
            model.addAttribute("loggedIn", true);
            model.addAttribute("currentUserId", userId);
        } else {
            model.addAttribute("loggedIn", false);
        }
        return "book/reader";
    }
}
