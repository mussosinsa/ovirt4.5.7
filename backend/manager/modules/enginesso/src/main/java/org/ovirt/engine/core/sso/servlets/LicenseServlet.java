package org.ovirt.engine.core.sso.servlets;

import java.io.IOException;

import javax.servlet.ServletConfig;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import org.apache.commons.lang.StringUtils;
import org.ovirt.engine.core.sso.api.SsoConstants;
import org.ovirt.engine.core.sso.api.SsoContext;
import org.ovirt.engine.core.sso.api.SsoSession;
import org.ovirt.engine.core.sso.license.LicenseCheckResult;
import org.ovirt.engine.core.sso.license.LicenseService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Shows the license page (state of the license, how to get a license, registration form) to authenticated users and
 * registers the submitted license codes.
 */
public class LicenseServlet extends HttpServlet {
    private static final long serialVersionUID = 3317246904211270125L;
    private static final Logger log = LoggerFactory.getLogger(LicenseServlet.class);

    private static final String LICENSE_PAGE = "/WEB-INF/license.jsp";
    private static final String LICENSE_CODE = "licenseCode";

    private SsoContext ssoContext;

    @Override
    public void init(ServletConfig config) throws ServletException {
        super.init(config);
        ssoContext = (SsoContext) config.getServletContext().getAttribute(SsoConstants.OVIRT_SSO_CONTEXT);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (getAuthenticatedSession(request) == null) {
            response.sendRedirect(ssoContext.getEngineUrl());
            return;
        }
        showPage(request, response, ssoContext.getLicenseService().check(), null);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SsoSession ssoSession = getAuthenticatedSession(request);
        if (ssoSession == null) {
            response.sendRedirect(ssoContext.getEngineUrl());
            return;
        }

        LicenseService licenseService = ssoContext.getLicenseService();
        LicenseCheckResult result;
        try {
            result = licenseService.register(StringUtils.defaultString(request.getParameter(LICENSE_CODE)));
        } catch (IOException ex) {
            log.error("Unable to store the license: {}", ex.toString());
            log.debug("Exception", ex);
            showPage(request, response, licenseService.check(), "STORE_FAILED");
            return;
        }

        if (!result.isValid()) {
            showPage(request, response, licenseService.check(), result.getStatus().name());
        } else if (StringUtils.isNotEmpty(ssoSession.getRedirectUri())) {
            // the login was interrupted by the license check, continue it
            response.sendRedirect(request.getContextPath() + SsoConstants.INTERACTIVE_REDIRECT_TO_MODULE_URI);
        } else {
            response.sendRedirect(request.getContextPath() + SsoConstants.LICENSE_URI);
        }
    }

    private void showPage(HttpServletRequest request,
            HttpServletResponse response,
            LicenseCheckResult license,
            String error) throws ServletException, IOException {
        request.setAttribute("license", license);
        request.setAttribute("licenseError", error);
        request.setAttribute("serverId", ssoContext.getLicenseService().getServerId());
        response.setHeader("Cache-Control", "no-store");
        request.getRequestDispatcher(LICENSE_PAGE).forward(request, response);
    }

    private static SsoSession getAuthenticatedSession(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        SsoSession ssoSession =
                session == null ? null : (SsoSession) session.getAttribute(SsoConstants.OVIRT_SSO_SESSION);
        return ssoSession != null && ssoSession.getStatus() == SsoSession.Status.authenticated ? ssoSession : null;
    }
}
