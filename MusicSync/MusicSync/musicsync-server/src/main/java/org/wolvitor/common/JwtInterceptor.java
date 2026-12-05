package org.wolvitor.common;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;
import org.wolvitor.common.controller.CampaignController;
import org.wolvitor.common.auth.AuthContext;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.utils.AuthUtils;

import java.util.Map;
import java.util.Optional;

/**
 * Guards every /api request (see WebConfig for the public exceptions):
 * <ol>
 *   <li>the Bearer token must be valid; its subject is the user id, which is
 *       stored on the request for {@link org.wolvitor.common.auth.CurrentUser};</li>
 *   <li>if the route contains a campaign id, that user must be a member of the
 *       campaign. This covers every campaign-scoped endpoint in one place.</li>
 * </ol>
 */
@Component
public class JwtInterceptor implements HandlerInterceptor {

    private static final String CAMPAIGN_ID_VARIABLE = "campaignId";

    private final CampaignRepository campaignRepository;

    public JwtInterceptor(CampaignRepository campaignRepository) {
        this.campaignRepository = campaignRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {

        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }

        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return false;
        }

        Optional<Long> userId = AuthUtils.verifyAndGetUserId(authHeader.substring(7));
        if (userId.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return false;
        }
        request.setAttribute(AuthContext.CURRENT_USER_ID, userId.get());

        Long campaignId = campaignIdOf(request, handler);
        if (campaignId != null && !campaignRepository.isMember(campaignId, userId.get())) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            return false;
        }
        return true;
    }

    /**
     * Reads the campaign id from the matched route: {campaignId} on feature
     * endpoints, or {id} on /api/campaigns/{id}/... . Returns null for routes
     * that aren't tied to one campaign. A value that isn't a number can't name
     * a campaign the caller belongs to, so it is treated as id -1 (denied).
     */
    @SuppressWarnings("unchecked")
    private Long campaignIdOf(HttpServletRequest request, Object handler) {
        Object attribute = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        if (!(attribute instanceof Map<?, ?> rawVariables)) {
            return null;
        }
        Map<String, String> variables = (Map<String, String>) rawVariables;

        String value = variables.get(CAMPAIGN_ID_VARIABLE);
        if (value == null && isCampaignController(handler)) {
            value = variables.get("id");
        }
        if (value == null) {
            return null;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return -1L;
        }
    }

    private static boolean isCampaignController(Object handler) {
        return handler instanceof HandlerMethod method
                && CampaignController.class.isAssignableFrom(method.getBeanType());
    }
}
