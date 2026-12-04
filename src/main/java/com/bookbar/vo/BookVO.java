package com.bookbar.vo;

import com.bookbar.pojo.Book;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 书籍展示对象（VO）。
 *
 * <p>单表实体承载不了联表字段：列表页要显示「分类名称」，而分类名在 book_category 表。
 * 按课程第 7 讲做法，用 VO 继承实体 + 追加展示字段，配合 resultMap 的
 * &lt;association&gt; 把 join 出来的列塞进来，不去污染 Book 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class BookVO extends Book {

    private static final long serialVersionUID = 1L;

    /** 分类名称（join book_category） */
    private String categoryName;

    /** 标签名拼接串，如「章回体 · 长篇」（join book_tag_rel / book_tag） */
    private String tagNames;

    /**
     * 封面占位色号 0-5。
     *
     * <p>维基文库没有封面图，用 CSS 渐变生成占位封面（任务文档第 10 节默认值 8）。
     * 用 id 取模保证同一本书每次颜色一致，不会刷新一次变一个色。
     */
    public int getCoverPalette() {
        Integer id = getId();
        return id == null ? 0 : Math.abs(id) % 6;
    }

    /** 占位封面显示的首字（用简体书名，取第一个非空白字符）。 */
    public String getCoverChar() {
        String t = getTitleSimple() != null ? getTitleSimple()
                : (getTitle() != null ? getTitle() : "书");
        t = t.trim();
        return t.isEmpty() ? "书" : t.substring(0, 1);
    }
}
