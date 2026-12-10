package com.rick.site.admin.web;

import com.rick.site.common.async.AsyncRunner;
import com.rick.site.i18n.service.DefaultLocaleResolver;
import com.rick.site.tenant.context.TenantContext;
import com.rick.site.tenant.entity.Tenant;
import org.springframework.stereotype.Component;
import org.springframework.ui.Model;

import java.util.List;

/**
 * 后台表单公共支撑(产品/新闻/视频/分类/企业信息/SEO 表单 Controller 共用)。
 *
 * <p>收敛各后台表单 Controller 重复出现的逻辑:
 * <ul>
 *   <li>语言解析:{@link #langOrDefault}({@code ?lang=} 空回退租户默认语言)、
 *       {@link #defaultLanguage};</li>
 *   <li>表单语言模型:{@link #addLanguages}(启用语种 + 默认语言)、
 *       {@link #targetLanguages}(翻译同步目标语种 = 启用语种 − 当前语种);</li>
 *   <li>异步翻译同步:{@link #submitSync}(租户上下文捕获 + 任务体 set/clear)。</li>
 * </ul>
 *
 * @author Rick.Xu
 */
@Component
public class AdminFormSupport {

    private final DefaultLocaleResolver localeResolver;
    private final AsyncRunner asyncRunner;

    public AdminFormSupport(DefaultLocaleResolver localeResolver, AsyncRunner asyncRunner) {
        this.localeResolver = localeResolver;
        this.asyncRunner = asyncRunner;
    }

    /** 当前编辑语言:{@code ?lang=} 参数为空时回退租户默认语言。 */
    public String langOrDefault(String lang) {
        return (lang == null || lang.isBlank()) ? localeResolver.defaultLanguage() : lang;
    }

    /** 租户默认语言。 */
    public String defaultLanguage() {
        return localeResolver.defaultLanguage();
    }

    /** 表单语言模型:languages(全部启用语种)+ defaultLanguage(默认语言)。 */
    public void addLanguages(Model model) {
        model.addAttribute("languages", localeResolver.supportedLanguages());
        model.addAttribute("defaultLanguage", localeResolver.defaultLanguage());
    }

    /** 同步目标语种:租户启用语种去掉当前编辑语种。 */
    public List<String> targetLanguages(String currentLang) {
        return localeResolver.supportedLanguages().stream()
                .filter(l -> !l.equals(currentLang))
                .toList();
    }

    /**
     * 提交翻译同步等耗时任务(逐语种调 LLM)到异步线程池,请求线程立即返回。
     * 租户上下文不隐式继承:在此捕获调用线程上下文,异步任务体里 set/clear
     * (约定见 {@link AsyncRunner} 类注释)。
     */
    public void submitSync(Runnable task) {
        Tenant tenant = TenantContext.require();
        asyncRunner.run(() -> {
            TenantContext.set(tenant);
            try {
                task.run();
            } finally {
                TenantContext.clear();
            }
        });
    }
}
