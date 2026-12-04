package com.bookbar.service;

import com.bookbar.pojo.BookChapter;
import com.bookbar.vo.ReaderVO;
import org.springframework.security.core.Authentication;

import java.util.List;

/** 章节业务接口。 */
public interface ChapterService {

    /**
     * 免费可读的章节数。
     *
     * <p>规则（任务文档第 10 节默认值 4）：VIP / ADMIN 可读全部；
     * USER 与访客只能读每本书前 3 章。
     */
    int FREE_CHAPTER_LIMIT = 3;

    /** 目录：只返回轻字段，不含正文。 */
    List<BookChapter> listChapters(Integer bookId);

    /**
     * 读取一章用于渲染阅读器。
     *
     * <p><b>权限判断放在这里而不是模板</b>：如果只在页面上隐藏正文，
     * 接口返回的 HTML 里仍带着全文，等于没拦。
     *
     * @param authentication 当前登录态，可为 null（访客）
     * @return 章节不存在返回 null
     */
    ReaderVO readChapter(Integer bookId, Integer chapterId, Authentication authentication);

    /** 判断当前登录态能否读全书。 */
    boolean canReadAll(Authentication authentication);
}
