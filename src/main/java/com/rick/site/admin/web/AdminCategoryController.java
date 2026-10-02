package com.rick.site.admin.web;

import com.rick.common.http.exception.BizException;
import com.rick.site.catalog.entity.Category;
import com.rick.site.catalog.entity.CategoryI18n;
import com.rick.site.catalog.service.CategoryService;
import com.rick.site.common.async.AsyncRunner;
import com.rick.site.i18n.service.DefaultLocaleResolver;
import com.rick.site.tenant.context.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Map;

/**
 * 后台分类管理(Phase 17):列表 + CRUD + 多语言 i18n 编辑。PRODUCT / NEWS / VIDEO 共用,type 区分。
 *
 * <p>i18n 以 name 为必填主字段,空则跳过该语言。按 (type, slug) 幂等 upsert。
 *
 * @author Rick.Xu
 */
@Controller
@RequestMapping("/admin/categories")
public class AdminCategoryController {

    private final CategoryService categoryService;
    private final DefaultLocaleResolver localeResolver;
    private final AsyncRunner asyncRunner;

    public AdminCategoryController(CategoryService categoryService, DefaultLocaleResolver localeResolver,
                                   AsyncRunner asyncRunner) {
        this.categoryService = categoryService;
        this.localeResolver = localeResolver;
        this.asyncRunner = asyncRunner;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("categories", categoryService.listByType("PRODUCT"));
        model.addAttribute("newsCategories", categoryService.listByType("NEWS"));
        model.addAttribute("videoCategories", categoryService.listByType("VIDEO"));
        return "admin/categories";
    }

    @GetMapping({"/new", "/{id}/edit"})
    public String form(@PathVariable(required = false) Long id,
                       @RequestParam(required = false) String lang,
                       @RequestParam(required = false) String type,
                       Model model) {
        String language = (lang == null || lang.isBlank()) ? localeResolver.defaultLanguage() : lang;
        Category category;
        Map<String, CategoryI18n> i18nMap;
        if (id == null) {
            category = new Category();
            // 新建时按 ?type= 预选类型(缺省 PRODUCT);编辑时保留既有 type
            category.setType(type != null && !type.isBlank() ? type : "PRODUCT");
            category.setStatus((short) 1);
            category.setSort(0);
            i18nMap = Map.of();
        } else {
            category = categoryService.selectById(id).orElse(null);
            i18nMap = (category != null) ? categoryService.loadI18nMap(id) : Map.of();
        }
        model.addAttribute("category", category);
        model.addAttribute("i18nMap", i18nMap);
        model.addAttribute("currentLang", language);
        addLanguages(model);
        return "admin/category-form";
    }

    @PostMapping("/save")
    public String save(Category category, HttpServletRequest req, RedirectAttributes ra) {
        String language = req.getParameter("language");
        try {
            Category saved = categoryService.saveCategory(category);
            String name = req.getParameter("name");
            if (name != null && !name.isBlank()) {
                CategoryI18n source = CategoryI18n.builder()
                        .language(language)
                        .name(name)
                        .description(req.getParameter("description"))
                        .build();
                categoryService.saveI18n(saved.getId(), source);
                if ("true".equals(req.getParameter("syncToOtherLanguages"))) {
                    // 翻译同步逐语种调 LLM,耗时较长,提交到异步线程池;请求线程立即返回。
                    // 租户上下文不隐式继承:在此捕获,异步任务体里 set/clear。
                    com.rick.site.tenant.entity.Tenant tenant = TenantContext.require();
                    java.util.List<String> targets = targetLanguages(language);
                    asyncRunner.run(() -> {
                        TenantContext.set(tenant);
                        try {
                            categoryService.syncToLanguages(saved.getId(), source, targets);
                        } finally {
                            TenantContext.clear();
                        }
                    });
                }
            }
            return "redirect:/admin/categories/" + saved.getId() + "/edit?lang=" + language;
        } catch (BizException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/categories";
        }
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        try {
            categoryService.delete(id);
        } catch (BizException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/categories";
    }

    private void addLanguages(Model model) {
        model.addAttribute("languages", localeResolver.supportedLanguages());
        model.addAttribute("defaultLanguage", localeResolver.defaultLanguage());
    }

    /** 同步目标语种:租户启用语种去掉当前编辑语种。 */
    private java.util.List<String> targetLanguages(String currentLang) {
        return localeResolver.supportedLanguages().stream()
                .filter(l -> !l.equals(currentLang))
                .toList();
    }
}
