package com.bookbar.service;

import com.bookbar.pojo.ReadingProgress;

/** 阅读进度业务接口。 */
public interface ReadingProgressService {

    /**
     * 保存进度（upsert）。
     *
     * @param percent 0-100，超出范围会被截断
     */
    void save(Integer userId, Integer bookId, Integer chapterId, double percent);

    /** 取进度，没有则返回 null。 */
    ReadingProgress get(Integer userId, Integer bookId);
}
