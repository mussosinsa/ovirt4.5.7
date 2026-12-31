package org.ovirt.engine.core.sso.servlets;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.commons.lang.StringUtils;
import org.ovirt.engine.core.sso.api.SsoConstants;
import org.ovirt.engine.core.sso.api.SsoContext;
import org.ovirt.engine.core.sso.api.SsoSession;
import org.ovirt.engine.core.sso.license.LicenseCheckResult;
import org.ovirt.engine.core.sso.service.SsoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class InteractiveRedirectToModuleServlet extends HttpServlet {
    private static final long serialVersionUID = -4283642288798438953L;
    private static Logger log = LoggerFactory.getLogger(InteractiveRedirectToModuleServlet.class);

    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (SsoService.isUserAuthenticated(request)) {
            SsoSession ssoSession = SsoService.getSsoSession(request);
            SsoContext ssoContext = SsoService.getSsoContext(request);
            if (isLicenseRequired(ssoSession.getRedirectUri(), ssoContext.getEngineUrl())) {
                LicenseCheckResult license = ssoContext.getLicenseService().check();
                if (!license.isValid()) {
                    log.warn("Login to the portal is not possible, state of the license: {}", license.getStatus());
                    response.sendRedirect(request.getContextPath() + SsoConstants.LICENSE_URI);
                    return;
                }
            }
            log.debug("User is authenticated redirecting to module");
            SsoService.redirectToModule(
                    request,
                    response);
        } else {
            SsoService.getSsoSession(request).setReauthenticate(false);
            response.sendRedirect(request.getContextPath() + SsoConstants.INTERACTIVE_LOGIN_FORM_URI);
        }
    }

    /**
     * The welcome page has to stay accessible without a license. It is recognized by the address which receives the
     * authorization code: a code sent to the welcome page doesn't open any of the portals. The scope can't be used, the
     * session keeps the one of the first login.
     */
    static boolean isLicenseRequired(String redirectUri, String engineUrl) {
        if (StringUtils.isEmpty(redirectUri)) {
            // SsoService.getRedirectUrl() uses the welcome page by default
            return false;
        }
        try {
            return !(new URI(engineUrl).getPath() + "/oauth2-callback").equals(new URI(redirectUri).getPath());
        } catch (URISyntaxException ex) {
            return true;
        }
    }
}
