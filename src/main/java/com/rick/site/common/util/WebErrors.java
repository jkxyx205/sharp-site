package com.rick.site.common.util;

import com.rick.common.http.exception.BizException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.function.Supplier;

/**
 * Web 层异常转换工具:「内容不存在」类业务异常对外语义是 404。
 *
 * @author Rick.Xu
 */
public final class WebErrors {

    private WebErrors() {
    }

    /** 执行查询;抛出的 {@link BizException} 转为 404(保留消息与原 cause)。 */
    public static <T> T or404(Supplier<T> query) {
        try {
            return query.get();
        } catch (BizException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage(), e);
        }
    }
}
