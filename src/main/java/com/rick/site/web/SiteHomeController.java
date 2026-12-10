package com.rick.site.web;

import com.rick.site.i18n.context.LocaleContext;
import com.rick.site.i18n.model.LocaleResolution;
import com.rick.site.seo.dto.SeoFallback;
import com.rick.site.seo.service.SeoConfigService;
import com.rick.site.tenant.context.TenantContext;
import com.rick.site.tenant.entity.Tenant;
import com.rick.site.theme.service.ThemeManifestResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 首页 Controller(TASK-0502 / TASK-1002)。
 *
 * <p>渲染首页:hero/company/cta 文案由前端模板 + {@code messages.json} 文案键提供
 * (不再有 {@code home_section} 表);产品/新闻/视频列表由 {@link FrontModelAssembler}
 * 注入(与 Preview / 静态生成三路一致)。
 * 语言来自 LocaleContext;默认语言 {@code /},其他语言 {@code /{locale}}。
 * SEO meta 由 {@link SeoConfigService} 解析(page_type="/",缺失回退请求 URL)。
 *
 * @author Rick.Xu
 */
@Controller
public class SiteHomeController {

    private final SeoConfigService seoService;
    private final ThemeManifestResolver manifestResolver;
    private final FrontModelAssembler frontModel;

    public SiteHomeController(SeoConfigService seoService, ThemeManifestResolver manifestResolver,
                             FrontModelAssembler frontModel) {
        this.seoService = seoService;
        this.manifestResolver = manifestResolver;
        this.frontModel = frontModel;
    }

    @GetMapping(value = {"/", "/{locale:[a-z]{2}-[a-z]{2}}", "/{locale:[a-z]{2}-[a-z]{2}}/"})
    public String index(HttpServletRequest request, Model model) {
        Tenant tenant = TenantContext.require();
        String defaultLanguage = manifestResolver.defaultLocale(tenant);
        LocaleResolution loc = LocaleContext.getOr(defaultLanguage, "/");

        // 全量列表 + 精选子集(Featured/Latest)+ categories(供模板按 categorySlug 过滤板块使用)。
        frontModel.applyHome(model, loc.language(), defaultLanguage);

        seoService.resolveView("/", null, loc.language(), defaultLanguage,
                new SeoFallback("", "", "", request.getRequestURL().toString())).applyTo(model);
        return manifestResolver.template(tenant, "index");
    }
}
