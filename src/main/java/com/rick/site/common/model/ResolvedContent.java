package com.rick.site.common.model;

/**
 * 内容展示解析结果的最小契约:能取到命中的 i18n 行(可能为 null)。
 *
 * <p>各服务的嵌套 record(ProductService.ResolvedProduct / ArticleService.ResolvedArticle /
 * VideoService.ResolvedVideo)组件名即 {@code i18n},record 访问器自动满足本接口。
 * 供 {@code I18nContentService} 在列表解析时按命中语种过滤。
 *
 * @param <I> i18n 行类型
 * @author Rick.Xu
 */
public interface ResolvedContent<I extends I18nRow> {

    /** 命中的 i18n 行;请求语种与默认语种均无内容时为 null。 */
    I i18n();
}
