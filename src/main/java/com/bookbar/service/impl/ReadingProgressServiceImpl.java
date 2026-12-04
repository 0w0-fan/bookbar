package com.bookbar.service.impl;

import com.bookbar.mapper.ReadingProgressMapper;
import com.bookbar.pojo.ReadingProgress;
import com.bookbar.service.ReadingProgressService;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** 阅读进度业务实现。 */
@Service
public class ReadingProgressServiceImpl implements ReadingProgressService {

    @Resource
    private ReadingProgressMapper readingProgressMapper;

    @Override
    public void save(Integer userId, Integer bookId, Integer chapterId, double percent) {
        if (userId == null || bookId == null) {
            return;
        }
        // 百分比收敛到 [0, 100]，避免前端传进来离谱数值污染库
        double p = Math.max(0d, Math.min(100d, percent));
        BigDecimal value = BigDecimal.valueOf(p).setScale(2, RoundingMode.HALF_UP);
        readingProgressMapper.upsert(userId, bookId, chapterId, value);
    }

    @Override
    public ReadingProgress get(Integer userId, Integer bookId) {
        if (userId == null || bookId == null) {
            return null;
        }
        return readingProgressMapper.findByUserAndBook(userId, bookId);
    }
}
