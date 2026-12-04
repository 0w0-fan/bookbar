package com.bookbar.service.impl;

import com.bookbar.mapper.BookChapterMapper;
import com.bookbar.mapper.BookMapper;
import com.bookbar.pojo.BookChapter;
import com.bookbar.service.ChapterService;
import com.bookbar.vo.BookVO;
import com.bookbar.vo.ReaderVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.List;

/** 章节业务实现。 */
@Service
public class ChapterServiceImpl implements ChapterService {

    private static final Logger log = LoggerFactory.getLogger(ChapterServiceImpl.class);

    @Resource
    private BookChapterMapper bookChapterMapper;
    @Resource
    private BookMapper bookMapper;

    @Override
    public List<BookChapter> listChapters(Integer bookId) {
        return bookId == null ? java.util.Collections.emptyList()
                : bookChapterMapper.listByBookId(bookId);
    }

    @Override
    public boolean canReadAll(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return false;
        }
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            String role = authority.getAuthority();
            if ("ROLE_VIP".equals(role) || "ROLE_ADMIN".equals(role)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public ReaderVO readChapter(Integer bookId, Integer chapterId, Authentication authentication) {
        if (bookId == null || chapterId == null) {
            return null;
        }
        BookVO book = bookMapper.findById(bookId);
        if (book == null) {
            return null;
        }

        // 单章查询：这一步才取 LONGTEXT 正文，且只有一行
        BookChapter chapter = bookChapterMapper.findContentById(chapterId);
        // 防止越书访问：URL 里的 chapterId 必须属于该 bookId
        if (chapter == null || !bookId.equals(chapter.getBookId())) {
            return null;
        }

        ReaderVO vo = new ReaderVO();
        vo.setBook(book);
        vo.setChapterNo(chapter.getChapterNo());
        vo.setTotalChapters(bookChapterMapper.countByBookId(bookId));
        vo.setFreeLimit(FREE_CHAPTER_LIMIT);

        // ---------- 权限判定 ----------
        // VIP / ADMIN 读全部；USER 与访客只读前 3 章
        boolean allowed = canReadAll(authentication)
                || chapter.getChapterNo() <= FREE_CHAPTER_LIMIT;

        if (allowed) {
            vo.setChapter(chapter);
            vo.setLocked(false);
            // 只有真正放行时才把正文留在对象里
            vo.setPrev(bookChapterMapper.findPrev(bookId, chapter.getChapterNo()));
            vo.setNext(bookChapterMapper.findNext(bookId, chapter.getChapterNo()));
        } else {
            // 关键：被锁时把正文清空，绝不让全文流到模板/HTML 里
            BookChapter lockedChapter = new BookChapter();
            lockedChapter.setId(chapter.getId());
            lockedChapter.setBookId(chapter.getBookId());
            lockedChapter.setChapterNo(chapter.getChapterNo());
            lockedChapter.setTitle(chapter.getTitle());
            lockedChapter.setWordCount(chapter.getWordCount());
            lockedChapter.setContent(null);
            vo.setChapter(lockedChapter);
            vo.setLocked(true);
            // 被锁时仍允许回到上一章（前 3 章范围内是自由的）
            vo.setPrev(bookChapterMapper.findPrev(bookId, chapter.getChapterNo()));
            vo.setNext(bookChapterMapper.findNext(bookId, chapter.getChapterNo()));
            log.debug("章节被锁：bookId={}, chapterNo={}, 需要 VIP", bookId, chapter.getChapterNo());
        }
        return vo;
    }
}
