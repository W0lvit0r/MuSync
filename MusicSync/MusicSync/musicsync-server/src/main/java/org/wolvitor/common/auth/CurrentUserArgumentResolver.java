package org.wolvitor.common.auth;

import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.server.ResponseStatusException;

/** Resolves {@link CurrentUser} parameters from the id the auth interceptor stored on the request. */
@Component
public class CurrentUserArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(CurrentUser.class)
                && Long.class.equals(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(MethodParameter parameter,
                                  ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest,
                                  WebDataBinderFactory binderFactory) {
        Object userId = webRequest.getAttribute(AuthContext.CURRENT_USER_ID, RequestAttributes.SCOPE_REQUEST);
        if (userId instanceof Long id) {
            return id;
        }
        // Only reachable if an endpoint using @CurrentUser is excluded from the
        // auth interceptor. Fail closed rather than run with a null user.
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }
}
