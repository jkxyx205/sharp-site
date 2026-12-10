package com.rick.site.seo.dto;

import com.rick.site.common.model.ContentView;

/**
 * SEO 回退值(TASK-1002):当 seo_config 无对应行时,由内容/请求派生的默认 meta 值。
 *
 * <p>由各 Controller 提供(页面标题、摘要、封面图、当前请求 URL 作 canonical),
 * 经 {@link com.rick.site.seo.service.SeoConfigService#resolveView} 与 seo_config 合并。
 *
 * @author Rick.Xu
 */
public record SeoFallback(String title, String description, String image, String canonical) {

    /**
     * 详情页回退值(产品/新闻/视频详情共用):title 取 seoTitle(缺失回退展示标题),
     * description 取 seoDescription(缺失回退展示副标题,再缺为空串),image 取封面。
     *
     * @param view      内容视图(ProductView/ArticleView/VideoView)
     * @param canonical 当前请求/页面 URL
     */
    public static SeoFallback forDetail(ContentView view, String canonical) {
        String title = view.seoTitle() != null ? view.seoTitle() : view.displayTitle();
        String description = view.seoDescription() != null ? view.seoDescription()
                : (view.displaySubtitle() != null ? view.displaySubtitle() : "");
        return new SeoFallback(title, description, view.cover(), canonical);
    }
}
