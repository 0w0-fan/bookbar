package com.bookbar.mapper;

import com.bookbar.vo.BookVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 书籍持久层。
 *
 * <p>多条件查询走 XML 动态 SQL（任务书表 6 R03：≥3 个条件可自由组合）。
 * 支持组合的条件：keyword（书名/作者/简体名）、categoryId、tagId、author。
 */
public interface BookMapper {

    /**
     * 多条件分页查询。分页由 PageHelper 在 Service 层开启，此处不写 LIMIT。
     *
     * @param keyword    关键词，匹配 title / title_simple / author
     * @param categoryId 分类 id
     * @param tagId      标签 id（需 join book_tag_rel）
     * @param author     作者精确/模糊匹配
     */
    List<BookVO> search(@Param("keyword") String keyword,
                        @Param("categoryId") Integer categoryId,
                        @Param("tagId") Integer tagId,
                        @Param("author") String author);

    /** 按主键查（含分类名）。 */
    BookVO findById(@Param("id") Integer id);

    /** 最新上架（按 create_time 倒序）。 */
    List<BookVO> findLatest(@Param("limit") int limit);

    /** 热门（按 heat 倒序）。 */
    List<BookVO> findHot(@Param("limit") int limit);

    /** 推荐（按字数倒序，代表「大部头」）。 */
    List<BookVO> findRecommended(@Param("limit") int limit);

    /** 该分类下书籍数（分类页用）。 */
    int countByCategory(@Param("categoryId") Integer categoryId);

    /** 阅读一次，热度 +1。 */
    int increaseHeat(@Param("id") Integer id);

    /** 重算热度：定时任务用（阶段 6 的 @Scheduled），按书架收藏数加权。 */
    int recalcHeat();
}
