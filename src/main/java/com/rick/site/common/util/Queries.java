package com.rick.site.common.util;

import java.util.List;
import java.util.Optional;

/**
 * 查询结果小工具:统一「取首行」惯用句。
 *
 * <p>sharp-database 的 {@code select} 返回 List;业务上按唯一键查询时取首行,
 * 空列表返回 {@link Optional#empty()}。避免各 Service 重复内联三元表达式。
 *
 * @author Rick.Xu
 */
public final class Queries {

    private Queries() {
    }

    /** 取列表首行;空列表返回 empty。 */
    public static <T> Optional<T> firstOrEmpty(List<T> found) {
        return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0));
    }
}
