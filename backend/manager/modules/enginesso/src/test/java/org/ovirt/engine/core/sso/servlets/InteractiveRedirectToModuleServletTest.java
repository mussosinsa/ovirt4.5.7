package org.ovirt.engine.core.sso.servlets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;

import javax.servlet.ServletContext;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.ovirt.engine.core.sso.api.SsoConstants;
import org.ovirt.engine.core.sso.api.SsoContext;
import org.ovirt.engine.core.sso.api.SsoSession;
import org.ovirt.engine.core.sso.license.LicenseCheckResult;
import org.ovirt.engine.core.sso.license.LicenseService;
import org.ovirt.engine.core.sso.license.LicenseStatus;

class InteractiveRedirectToModuleServletTest {
    private static final String ENGINE_URL = "http://engine.example.com/ovirt-engine";
    private static final String WELCOME_CALLBACK = "https://engine.example.com:443/ovirt-engine/oauth2-callback";
    private static final String WEBADMIN_CALLBACK =
            "https://engine.example.com:443/ovirt-engine/webadmin/sso/oauth2-callback";

    private final HttpServletRequest request = mock(HttpServletRequest.class);
    private final HttpServletResponse response = mock(HttpServletResponse.class);
    private final LicenseService licenseService = mock(LicenseService.class);
    private final SsoSession ssoSession = new SsoSession();

    @BeforeEach
    void setUp() {
        ServletContext servletContext = mock(ServletContext.class);
        SsoContext ssoContext = mock(SsoContext.class);
        HttpSession session = mock(HttpSession.class);
        when(request.getServletContext()).thenReturn(servletContext);
        when(request.getContextPath()).thenReturn("/ovirt-engine/sso");
        when(request.getSession()).thenReturn(session);
        when(request.getSession(false)).thenReturn(session);
        when(servletContext.getAttribute(SsoConstants.OVIRT_SSO_CONTEXT)).thenReturn(ssoContext);
        when(session.getAttribute(SsoConstants.OVIRT_SSO_SESSION)).thenReturn(ssoSession);
        when(ssoContext.getEngineUrl()).thenReturn(ENGINE_URL);
        when(ssoContext.getLicenseService()).thenReturn(licenseService);

        ssoSession.setClientId("client");
        ssoSession.setStatus(SsoSession.Status.authenticated);
        ssoSession.setAuthorizationCode("code1");
        ssoSession.setScope("ovirt-app-admin ovirt-app-api");
        ssoSession.setRedirectUri(WEBADMIN_CALLBACK);
    }

    @Test
    void portalWithoutLicense() throws Exception {
        when(licenseService.check()).thenReturn(new LicenseCheckResult(LicenseStatus.EXPIRED));
        new InteractiveRedirectToModuleServlet().service(request, response);
        verify(response).sendRedirect("/ovirt-engine/sso/license");
        // needed to continue after the registration
        assertTrue(WEBADMIN_CALLBACK.equals(ssoSession.getRedirectUri()));
    }

    @Test
    void portalWithLicense() throws Exception {
        when(licenseService.check()).thenReturn(new LicenseCheckResult(LicenseStatus.VALID));
        new InteractiveRedirectToModuleServlet().service(request, response);
        verify(response).sendRedirect(contains("/ovirt-engine/webadmin/sso/oauth2-callback?code=code1"));
    }

    @Test
    void welcomePageWithoutLicense() throws Exception {
        when(licenseService.check()).thenReturn(new LicenseCheckResult(LicenseStatus.MISSING));
        ssoSession.setRedirectUri(WELCOME_CALLBACK);
        new InteractiveRedirectToModuleServlet().service(request, response);
        verify(response).sendRedirect(startsWith(WELCOME_CALLBACK));
    }

    @Test
    void notAuthenticated() throws Exception {
        ssoSession.setStatus(SsoSession.Status.unauthenticated);
        new InteractiveRedirectToModuleServlet().service(request, response);
        verify(response).sendRedirect("/ovirt-engine/sso/login.html");
    }

    @Test
    void onlyTheWelcomePageIsExempted() {
        assertFalse(InteractiveRedirectToModuleServlet.isLicenseRequired(null, ENGINE_URL));
        assertFalse(InteractiveRedirectToModuleServlet.isLicenseRequired(WELCOME_CALLBACK, ENGINE_URL));
        for (String uri : Arrays.asList(
                WEBADMIN_CALLBACK,
                "https://engine.example.com/ovirt-engine/web-ui/sso/oauth2-callback",
                "https://engine.example.com/ovirt-engine/webadmin/../oauth2-callback",
                "https://engine.example.com/ovirt-engine/webadmin/sso/oauth2-callback?a=/ovirt-engine/oauth2-callback",
                "https://engine.example.com/ovirt-engine-grafana/login/generic_oauth",
                "not a uri")) {
            assertTrue(InteractiveRedirectToModuleServlet.isLicenseRequired(uri, ENGINE_URL), uri);
        }
    }
}
