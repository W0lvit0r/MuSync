package org.wolvitor.common.auth;

/** Request attribute names shared by the auth interceptor and argument resolver. */
public final class AuthContext {

    /** Holds the {@code Long} id of the user whose JWT authenticated this request. */
    public static final String CURRENT_USER_ID = AuthContext.class.getName() + ".CURRENT_USER_ID";

    private AuthContext() {
    }
}
