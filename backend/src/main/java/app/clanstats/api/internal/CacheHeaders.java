package app.clanstats.api.internal;

import org.jspecify.annotations.Nullable;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/**
 * Lets clients and proxies cache successful API responses for a minute. Statistics change at most
 * every few minutes; ETags make revalidation cheap. Error responses are not cached.
 */
@ControllerAdvice(basePackageClasses = CacheHeaders.class)
class CacheHeaders implements ResponseBodyAdvice<Object> {

    private static final String SUCCESS = "max-age=60, public";

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    @Override
    public @Nullable Object beforeBodyWrite(
            @Nullable Object body,
            MethodParameter returnType,
            MediaType contentType,
            Class<? extends HttpMessageConverter<?>> converterType,
            ServerHttpRequest request,
            ServerHttpResponse response) {
        boolean error = body instanceof ProblemDetail;
        response.getHeaders().set(HttpHeaders.CACHE_CONTROL, error ? "no-store" : SUCCESS);
        return body;
    }
}
