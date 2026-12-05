package org.wolvitor.common.auth;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Injects the id of the authenticated user into a controller parameter.
 * The id is taken from the verified JWT by {@link org.wolvitor.common.JwtInterceptor},
 * never from the request itself, so a client cannot act as another user.
 *
 * <pre>
 * public ResponseEntity&lt;?&gt; get(@PathVariable Long campaignId, @CurrentUser Long userId)
 * </pre>
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface CurrentUser {
}
