package com.rick.site.common.model;

/**
 * 含富文本 content 列的 i18n 行实体。
 *
 * <p>实现类(ProductI18n / ArticleI18n / VideoI18n)的 content 在保存前统一经
 * {@code HtmlSanitizer} 清洗(CLAUDE.md §9);无 content 的 i18n 行
 * (如 CategoryI18n)不实现本接口即自动跳过清洗。
 * Lombok {@code @Getter/@Setter} 生成的方法即满足本接口。
 *
 * @author Rick.Xu
 */
public interface RichText {

    String getContent();

    void setContent(String content);
}
