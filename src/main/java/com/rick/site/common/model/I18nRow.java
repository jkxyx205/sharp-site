package com.rick.site.common.model;

/**
 * 多语言 i18n 行实体的最小契约:能取到语种标签。
 *
 * <p>ProductI18n / ArticleI18n / VideoI18n / CategoryI18n 均有 {@code language} 列,
 * Lombok {@code @Getter} 生成的 {@code getLanguage()} 即满足本接口。
 * 供 {@code I18nEntityService} 构建 language→row 映射与幂等 upsert 使用。
 *
 * @author Rick.Xu
 */
public interface I18nRow {

    String getLanguage();
}
