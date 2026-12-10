package com.rick.site.i18n.service;

import com.rick.site.i18n.SupportedLanguage;
import com.rick.site.i18n.context.LocaleContext;
import com.rick.site.i18n.model.LanguageOption;
import com.rick.site.i18n.model.LocaleResolution;
import com.rick.site.theme.model.ThemeManifest;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 语言切换链接构造(前台 SiteCommonAttributes 与静态生成 StaticSiteGenerator 共用)。
 *
 * <p>默认语种无前缀(如 {@code /products}),其他语种带小写前缀(如 {@code /zh-cn/products},
 * 匹配路由 {@code /[a-z]{2}-[a-z]{2}}/...});当前有效路径取自 {@link LocaleContext}
 * (缺失回退 {@code /})。单语言主题不渲染切换(返回空列表)。
 *
 * @author Rick.Xu
 */
public final class LanguageOptions {

    private LanguageOptions() {
    }

    /** 构造当前页各语言切换链接;单语言主题返回空列表。 */
    public static List<LanguageOption> forManifest(ThemeManifest manifest) {
        if (!manifest.isMultiLanguage()) {
            return List.of();
        }
        String effective = LocaleContext.get().map(LocaleResolution::effectivePath).orElse("/");
        String defaultLanguage = manifest.defaultLocale();
        List<LanguageOption> options = new ArrayList<>();
        for (String lang : manifest.locales()) {
            String path = lang.equals(defaultLanguage)
                    ? effective
                    : "/" + lang.toLowerCase(Locale.ROOT) + effective;
            options.add(new LanguageOption(lang, SupportedLanguage.labelOf(lang), path));
        }
        return options;
    }
}
