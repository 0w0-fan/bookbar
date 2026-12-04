package com.bookbar.controller;

import com.bookbar.common.LoginUserHelper;
import com.bookbar.pojo.*;
import com.bookbar.service.AdminService;
import com.bookbar.service.BookService;
import com.bookbar.vo.BookVO;
import com.bookbar.vo.CommentVO;
import com.github.pagehelper.PageInfo;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.annotation.Resource;
import java.util.List;

/**
 * 后台管理控制器。
 *
 * <p>整类都在 /admin/** 下，由 SecurityConfig 的 {@code hasRole("ADMIN")} 统一拦截，
 * 方法内不再重复判权（判权只写一处，避免遗漏）。
 *
 * <p>所有写操作走 PRG 模式（Post → Redirect → Get）：
 * 成功后重定向到列表页并带 flash 消息，刷新不会重复提交。
 */
@Controller
@RequestMapping("/admin")
public class AdminController {

    /** 后台每页条数 */
    private static final int PAGE_SIZE = 10;

    @Resource private AdminService adminService;
    @Resource private BookService bookService;
    @Resource private LoginUserHelper loginUserHelper;

    /* ==================== 书籍 ==================== */

    /** 接口 #21：GET /admin/books 书籍列表（分页 + 筛选）。 */
    @GetMapping("/books")
    public String books(@RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
                        @RequestParam(value = "keyword", required = false) String keyword,
                        @RequestParam(value = "categoryId", required = false) Integer categoryId,
                        @RequestParam(value = "status", required = false) Integer status,
                        Model model) {
        PageInfo<BookVO> page = adminService.searchBooks(keyword, categoryId, status,
                pageNum, PAGE_SIZE);
        model.addAttribute("page", page);
        model.addAttribute("books", page.getList());
        model.addAttribute("keyword", keyword);
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("status", status);
        model.addAttribute("categories", adminService.listCategories());
        model.addAttribute("pageNum", page.getPageNum());
        model.addAttribute("pages", page.getPages());
        model.addAttribute("total", page.getTotal());
        return "admin/books";
    }

    /** 接口 #22：GET /admin/books/new 新增表单。 */
    @GetMapping("/books/new")
    public String newBook(Model model) {
        model.addAttribute("book", new Book());
        model.addAttribute("categories", adminService.listCategories());
        model.addAttribute("mode", "create");
        return "admin/book-form";
    }

    /** 接口 #23：GET /admin/books/{id}/edit 编辑表单（数据回显）。 */
    @GetMapping("/books/{id}/edit")
    public String editBook(@PathVariable("id") Integer id, Model model) {
        Book book = adminService.findBook(id);
        if (book == null) {
            return "redirect:/admin/books";
        }
        model.addAttribute("book", book);
        model.addAttribute("categories", adminService.listCategories());
        model.addAttribute("mode", "edit");
        return "admin/book-form";
    }

    /** 接口 #24：POST /admin/books 新增。 */
    @PostMapping("/books")
    public String createBook(@ModelAttribute Book book, RedirectAttributes ra) {
        try {
            adminService.createBook(book);
            ra.addFlashAttribute("msg", "新增成功：" + book.getTitle());
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/books/new";
        }
        return "redirect:/admin/books";
    }

    /** 接口 #25：PUT /admin/books/{id} 修改（表单用 _method=put）。 */
    @PutMapping("/books/{id}")
    public String updateBook(@PathVariable("id") Integer id,
                             @ModelAttribute Book book,
                             RedirectAttributes ra) {
        book.setId(id);
        try {
            adminService.updateBook(book);
            ra.addFlashAttribute("msg", "修改成功");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/books/" + id + "/edit";
        }
        return "redirect:/admin/books";
    }

    /** 接口 #26：DELETE /admin/books/{id} 删除（级联清理五张关联表）。 */
    @DeleteMapping("/books/{id}")
    public String deleteBook(@PathVariable("id") Integer id, RedirectAttributes ra) {
        try {
            adminService.deleteBook(id);
            ra.addFlashAttribute("msg", "已删除，关联的章节/书架/进度/书评一并清理");
        } catch (Exception e) {
            ra.addFlashAttribute("error", "删除失败：" + e.getMessage());
        }
        return "redirect:/admin/books";
    }

    /* ==================== 章节 ==================== */

    /** 接口 #27：GET /admin/books/{bookId}/chapters 章节列表。 */
    @GetMapping("/books/{bookId}/chapters")
    public String chapters(@PathVariable("bookId") Integer bookId, Model model) {
        Book book = adminService.findBook(bookId);
        if (book == null) {
            return "redirect:/admin/books";
        }
        model.addAttribute("book", book);
        model.addAttribute("chapters", adminService.listChapters(bookId));
        return "admin/chapters";
    }

    /** 接口 #28：GET /admin/chapters/new?bookId= 新增章节表单。 */
    @GetMapping("/chapters/new")
    public String newChapter(@RequestParam("bookId") Integer bookId, Model model) {
        BookChapter chapter = new BookChapter();
        chapter.setBookId(bookId);
        chapter.setVolume("");
        model.addAttribute("chapter", chapter);
        model.addAttribute("book", adminService.findBook(bookId));
        model.addAttribute("mode", "create");
        return "admin/chapter-form";
    }

    /** 接口 #29：GET /admin/chapters/{id}/edit 编辑章节（回显，含正文）。 */
    @GetMapping("/chapters/{id}/edit")
    public String editChapter(@PathVariable("id") Integer id, Model model) {
        BookChapter chapter = adminService.findChapter(id);
        if (chapter == null) {
            return "redirect:/admin/books";
        }
        model.addAttribute("chapter", chapter);
        model.addAttribute("book", adminService.findBook(chapter.getBookId()));
        model.addAttribute("mode", "edit");
        return "admin/chapter-form";
    }

    @PostMapping("/chapters")
    public String createChapter(@ModelAttribute BookChapter chapter, RedirectAttributes ra) {
        try {
            adminService.createChapter(chapter);
            ra.addFlashAttribute("msg", "章节已新增");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/books/" + chapter.getBookId() + "/chapters";
    }

    @PutMapping("/chapters/{id}")
    public String updateChapter(@PathVariable("id") Integer id,
                                @ModelAttribute BookChapter chapter,
                                RedirectAttributes ra) {
        chapter.setId(id);
        try {
            adminService.updateChapter(chapter);
            ra.addFlashAttribute("msg", "章节已修改");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/books/" + chapter.getBookId() + "/chapters";
    }

    @DeleteMapping("/chapters/{id}")
    public String deleteChapter(@PathVariable("id") Integer id,
                                @RequestParam("bookId") Integer bookId,
                                RedirectAttributes ra) {
        adminService.deleteChapter(id);
        ra.addFlashAttribute("msg", "章节已删除");
        return "redirect:/admin/books/" + bookId + "/chapters";
    }

    /* ==================== 用户 ==================== */

    /** 接口 #30：GET /admin/users 用户列表。 */
    @GetMapping("/users")
    public String users(@RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
                        @RequestParam(value = "keyword", required = false) String keyword,
                        Authentication authentication, Model model) {
        PageInfo<SysUser> page = adminService.searchUsers(keyword, pageNum, PAGE_SIZE);
        model.addAttribute("page", page);
        model.addAttribute("users", page.getList());
        model.addAttribute("keyword", keyword);
        model.addAttribute("pageNum", page.getPageNum());
        model.addAttribute("pages", page.getPages());
        model.addAttribute("total", page.getTotal());
        model.addAttribute("currentUserId", loginUserHelper.getCurrentUserId(authentication));
        return "admin/users";
    }

    /** 接口 #31：PUT /admin/users/{id} 改角色与状态。 */
    @PutMapping("/users/{id}")
    public String updateUser(@PathVariable("id") Integer id,
                             @RequestParam("role") String role,
                             @RequestParam("status") Integer status,
                             Authentication authentication,
                             RedirectAttributes ra) {
        try {
            adminService.updateUserRoleStatus(id, role, status,
                    loginUserHelper.getCurrentUserId(authentication));
            ra.addFlashAttribute("msg", "用户已更新");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/users";
    }

    /** 接口 #32：DELETE /admin/users/{id} 删除用户。 */
    @DeleteMapping("/users/{id}")
    public String deleteUser(@PathVariable("id") Integer id,
                             Authentication authentication,
                             RedirectAttributes ra) {
        try {
            adminService.deleteUser(id, loginUserHelper.getCurrentUserId(authentication));
            ra.addFlashAttribute("msg", "用户已删除");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/users";
    }

    /* ==================== 分类 ==================== */

    /** 接口 #33：GET /admin/categories 分类管理。 */
    @GetMapping("/categories")
    public String categories(Model model) {
        model.addAttribute("categories", adminService.listCategories());
        return "admin/categories";
    }

    @PostMapping("/categories")
    public String createCategory(@ModelAttribute BookCategory category, RedirectAttributes ra) {
        try {
            category.setId(null);
            adminService.saveCategory(category);
            ra.addFlashAttribute("msg", "分类已新增");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/categories";
    }

    @PutMapping("/categories/{id}")
    public String updateCategory(@PathVariable("id") Integer id,
                                 @ModelAttribute BookCategory category,
                                 RedirectAttributes ra) {
        category.setId(id);
        try {
            adminService.saveCategory(category);
            ra.addFlashAttribute("msg", "分类已修改");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/categories";
    }

    @DeleteMapping("/categories/{id}")
    public String deleteCategory(@PathVariable("id") Integer id, RedirectAttributes ra) {
        adminService.deleteCategory(id);
        ra.addFlashAttribute("msg", "分类已删除（原属该分类的书籍变为未分类）");
        return "redirect:/admin/categories";
    }

    /* ==================== 标签 ==================== */

    /** 接口 #36：GET /admin/tags 标签管理。 */
    @GetMapping("/tags")
    public String tags(Model model) {
        model.addAttribute("tags", adminService.listTags());
        return "admin/tags";
    }

    @PostMapping("/tags")
    public String createTag(@ModelAttribute BookTag tag, RedirectAttributes ra) {
        try {
            tag.setId(null);
            adminService.saveTag(tag);
            ra.addFlashAttribute("msg", "标签已新增");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/tags";
    }

    @PutMapping("/tags/{id}")
    public String updateTag(@PathVariable("id") Integer id,
                            @ModelAttribute BookTag tag,
                            RedirectAttributes ra) {
        tag.setId(id);
        try {
            adminService.saveTag(tag);
            ra.addFlashAttribute("msg", "标签已修改");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/tags";
    }

    @DeleteMapping("/tags/{id}")
    public String deleteTag(@PathVariable("id") Integer id, RedirectAttributes ra) {
        adminService.deleteTag(id);
        ra.addFlashAttribute("msg", "标签已删除");
        return "redirect:/admin/tags";
    }

    /* ==================== 书评 ==================== */

    /** 接口 #39：GET /admin/comments 书评管理。 */
    @GetMapping("/comments")
    public String comments(@RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
                           @RequestParam(value = "keyword", required = false) String keyword,
                           Model model) {
        PageInfo<CommentVO> page = adminService.searchComments(keyword, pageNum, PAGE_SIZE);
        model.addAttribute("page", page);
        model.addAttribute("comments", page.getList());
        model.addAttribute("keyword", keyword);
        model.addAttribute("pageNum", page.getPageNum());
        model.addAttribute("pages", page.getPages());
        model.addAttribute("total", page.getTotal());
        return "admin/comments";
    }

    /** 接口 #40：DELETE /admin/comments/{id} 删除违规书评。 */
    @DeleteMapping("/comments/{id}")
    public String deleteComment(@PathVariable("id") Integer id, RedirectAttributes ra) {
        adminService.deleteComment(id);
        ra.addFlashAttribute("msg", "书评已删除");
        return "redirect:/admin/comments";
    }
}
