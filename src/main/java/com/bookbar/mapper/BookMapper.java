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

    // ==================== 后台管理（阶段 5）====================

    /**
     * 后台列表：与前台 search 的区别是 <b>不过滤下架书</b>，
     * 且可以按 status 精确筛选（后台要能看到草稿/下架的书）。
     */
    List<BookVO> adminSearch(@Param("keyword") String keyword,
                             @Param("categoryId") Integer categoryId,
                             @Param("status") Integer status);

    /** 后台编辑回显：查原始实体（含 status，含繁体 title）。 */
    com.bookbar.pojo.Book findEntityById(@Param("id") Integer id);

    /** 新增书籍，回填主键。 */
    int insert(com.bookbar.pojo.Book book);

    /** 修改书籍。 */
    int update(com.bookbar.pojo.Book book);

    /** 删除书籍（章节/书架/进度/书评/标签关联由外键 ON DELETE CASCADE 清理）。 */
    int deleteById(@Param("id") Integer id);

    // ==================== 统计重算（阶段 6 异步任务）====================

    /**
     * 一条 SQL 重算全部书籍热度。
     *
     * <p>热度 = 收藏数×5 + 书评数×3 + 阅读人数×1。
     * 用 JOIN 子查询一次性更新，而不是「查出来再逐条 update」：
     * 50 本书逐条更新要 51 次往返，一条 SQL 就够，且天然原子。
     *
     * @return 受影响行数
     */
    int recalcHeatAll();

    /** 全部书籍 id，章节统计校准用。 */
    List<Integer> listAllIds();

    /**
     * 按实际章节校准某本书的 chapter_count 与 word_count。
     * 章节增删后调用，避免 book 表的冗余统计字段与实际不符。
     */
    int syncChapterStats(@Param("bookId") Integer bookId);

    /** 重算热度：定时任务用（阶段 6 的 @Scheduled），按书架收藏数加权。 */
    int recalcHeat();
}
