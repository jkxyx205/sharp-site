package com.rick.site.common.model;

/**
 * 前台内容视图 DTO 的公共取值面(ProductView / ArticleView / VideoView 实现)。
 *
 * <p>供 {@link com.rick.site.seo.dto.SeoFallback#forDetail} 统一派生详情页 SEO 回退值:
 * title 取 {@link #seoTitle()}(缺失回退 {@link #displayTitle()}),description 取
 * {@link #seoDescription()}(缺失回退 {@link #displaySubtitle()},再缺为空串),
 * image 取 {@link #cover()},canonical 由调用方提供。
 *
 * @author Rick.Xu
 */
public interface ContentView {

    /** SEO 标题(i18n 字段,可能为 null)。 */
    String seoTitle();

    /** SEO 描述(i18n 字段,可能为 null)。 */
    String seoDescription();

    /** 封面图 URL(可能为 null)。 */
    String cover();

    /** 展示标题(ProductView/VideoView → name,ArticleView → title);from() 内已做 i18n 缺失回退 slug。 */
    String displayTitle();

    /** 展示副标题(ProductView/VideoView → subtitle,ArticleView → summary);可能为 null。 */
    String displaySubtitle();
}
