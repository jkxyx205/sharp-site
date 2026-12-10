package com.rick.site.web;

import com.rick.site.catalog.service.CategoryService;
import com.rick.site.news.dto.ArticleView;
import com.rick.site.news.service.ArticleService;
import com.rick.site.product.dto.ProductView;
import com.rick.site.product.service.ProductService;
import com.rick.site.video.dto.VideoView;
import com.rick.site.video.service.VideoService;
import org.springframework.stereotype.Component;
import org.springframework.ui.Model;

import java.util.List;

/**
 * 前台页面模型装配器:首页/通用页的内容列表与精选子集注入。
 *
 * <p>线上(SiteHomeController/SitePageController)、预览(PreviewController)与静态生成
 * (StaticSiteGenerator,经 ctxToModel 桥接回灌 Thymeleaf Context)三路渲染共用本装配器,
 * 保证模型形状一致;首页精选条数(HOME_*_LIMIT)亦收敛于此。
 *
 * <p>数据语义遵循服务层:listForDisplay 仅返回指定语种已维护 i18n 的内容;
 * categories 为全量(categoryService.selectAll),供模板按 categorySlug 过滤板块。
 *
 * @author Rick.Xu
 */
@Component
public class FrontModelAssembler {

    /** 首页「Latest News」展示条数(取最新已发布文章)。 */
    private static final int HOME_NEWS_LIMIT = 5;
    /** 首页「Featured Products」展示条数(取上架产品前 N)。 */
    private static final int HOME_PRODUCT_LIMIT = 8;
    /** 首页「Featured Videos」展示条数(取上架视频前 N)。 */
    private static final int HOME_VIDEO_LIMIT = 8;

    private final ProductService productService;
    private final ArticleService articleService;
    private final VideoService videoService;
    private final CategoryService categoryService;

    public FrontModelAssembler(ProductService productService, ArticleService articleService,
                               VideoService videoService, CategoryService categoryService) {
        this.productService = productService;
        this.articleService = articleService;
        this.videoService = videoService;
        this.categoryService = categoryService;
    }

    /**
     * 首页模型:allProducts/allNews/allVideos 全量 + products/news/videos 精选子集
     * (Featured/Latest)+ categories。
     */
    public void applyHome(Model model, String language, String defaultLanguage) {
        List<ProductView> allProducts = productViews(language, defaultLanguage);
        List<ArticleView> allNews = articleViews(language, defaultLanguage);
        List<VideoView> allVideos = videoViews(language, defaultLanguage);
        model.addAttribute("allProducts", allProducts);
        model.addAttribute("allNews", allNews);
        model.addAttribute("products", allProducts.stream().limit(HOME_PRODUCT_LIMIT).toList());
        model.addAttribute("news", allNews.stream().limit(HOME_NEWS_LIMIT).toList());
        model.addAttribute("categories", categoryService.selectAll());
        model.addAttribute("allVideos", allVideos);
        model.addAttribute("videos", allVideos.stream().limit(HOME_VIDEO_LIMIT).toList());
    }

    /** 通用页面(about/contact/info 等)模型:products/news/videos 全量列表 + categories。 */
    public void applyStaticPage(Model model, String language, String defaultLanguage) {
        model.addAttribute("products", productViews(language, defaultLanguage));
        model.addAttribute("news", articleViews(language, defaultLanguage));
        model.addAttribute("videos", videoViews(language, defaultLanguage));
        model.addAttribute("categories", categoryService.selectAll());
    }

    private List<ProductView> productViews(String language, String defaultLanguage) {
        return productService.listForDisplay(language, defaultLanguage).stream()
                .map(ProductView::from).toList();
    }

    private List<ArticleView> articleViews(String language, String defaultLanguage) {
        return articleService.listForDisplay(language, defaultLanguage).stream()
                .map(ArticleView::from).toList();
    }

    private List<VideoView> videoViews(String language, String defaultLanguage) {
        return videoService.listForDisplay(language, defaultLanguage).stream()
                .map(VideoView::from).toList();
    }
}
