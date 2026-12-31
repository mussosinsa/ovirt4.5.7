<%@ page pageEncoding="UTF-8" session="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="obrand" uri="obrand" %>
<%@ taglib prefix="sso" tagdir="/WEB-INF/tags" %>

<fmt:setLocale value="${locale}" />
<fmt:setBundle basename="sso-messages" var="licensepage" />
<sso:getContext var="ssoContext" locale="ssoLocale" />

<!DOCTYPE html>
<html>
<head>
    <meta charset="utf-8">
    <meta http-equiv="X-UA-Compatible" content="IE=edge">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <obrand:favicon />
    <title>
        OV-Works Engine
        <fmt:message key="licensepage.title" bundle="${licensepage}" />
    </title>
    <obrand:stylesheets />
    <obrand:javascripts />
    <style>
        .ovworks-logo {
            display: block;
            width: 120px;
            height: 45px;
            background: url(images/ovworks_logo.png) no-repeat;
            background-size: 120px 45px;
        }
        .license-info { margin-bottom: 16px; }
        .license-steps { margin: 8px 0 16px 20px; list-style: decimal; }
        .license-value { word-break: break-all; font-family: monospace; }
        .license-code { height: 160px; font-family: monospace; resize: vertical; }
    </style>
</head>
<body class="ovirt-container">
    <obrand:background-image />

    <div class="pf-c-login">
        <div class="pf-c-login__container">
            <header class="pf-c-login__header">
                <a href="${ssoContext.engineUrl}" class="pf-c-brand obrand_loginPageLogoLink">
                    <div class="ovworks-logo"></div>
                </a>
            </header>

            <main class="pf-c-login__main">
                <header class="pf-c-login__main-header">
                    <h1 class="pf-c-title pf-m-3xl">
                        <fmt:message key="licensepage.title" bundle="${licensepage}" />
                    </h1>
                </header>

                <div class="pf-c-login__main-body">
                    <div class="license-info">
                        <c:if test="${!license.valid}">
                            <p><fmt:message key="licensepage.intro" bundle="${licensepage}" /></p>
                        </c:if>
                        <p id="licenseStatus">
                            <strong><fmt:message key="licensepage.status.${license.status}" bundle="${licensepage}" /></strong>
                        </p>
                        <c:if test="${license.info != null}">
                            <c:if test="${not empty license.info.licenseType}">
                                <p>
                                    <fmt:message key="licensepage.type" bundle="${licensepage}" />:
                                    <c:out value="${license.info.licenseType}" />
                                </p>
                            </c:if>
                            <p>
                                <fmt:message key="licensepage.issuedate" bundle="${licensepage}" />:
                                <c:out value="${license.info.issueDate}" />
                            </p>
                            <p>
                                <fmt:message key="licensepage.expiredate" bundle="${licensepage}" />:
                                <c:out value="${license.info.expireDate}" />
                            </p>
                        </c:if>
                        <c:if test="${license.valid}">
                            <p>
                                <a href="${ssoContext.engineUrl}">
                                    <fmt:message key="licensepage.continue" bundle="${licensepage}" />
                                </a>
                            </p>
                        </c:if>
                    </div>

                    <h2 class="pf-c-title pf-m-xl">
                        <fmt:message key="licensepage.howto.title" bundle="${licensepage}" />
                    </h2>
                    <ol class="license-steps">
                        <li><fmt:message key="licensepage.howto.step1" bundle="${licensepage}" /></li>
                        <li>
                            <fmt:message key="licensepage.howto.step2" bundle="${licensepage}" />
                            (<a href="http://www.saeoll.com" target="_blank" rel="noopener noreferrer"><fmt:message key="licensepage.vendor" bundle="${licensepage}" /></a>)
                        </li>
                        <li><fmt:message key="licensepage.howto.step3" bundle="${licensepage}" /></li>
                    </ol>

                    <div class="license-info">
                        <span class="pf-c-form__label-text">
                            <fmt:message key="licensepage.serverid" bundle="${licensepage}" />
                        </span>
                        <c:choose>
                            <c:when test="${serverId != null}">
                                <p>
                                    <span class="license-value" id="serverId"><c:out value="${serverId}" /></span>
                                    <button type="button" class="pf-c-button pf-m-link" id="copyServerId"
                                        data-copied="<fmt:message key="licensepage.copied" bundle="${licensepage}" />"
                                    ><fmt:message key="licensepage.copy" bundle="${licensepage}" /></button>
                                </p>
                            </c:when>
                            <c:otherwise>
                                <p><fmt:message key="licensepage.serverid.unavailable" bundle="${licensepage}" /></p>
                            </c:otherwise>
                        </c:choose>
                    </div>

                    <form
                        novalidate class="pf-c-form" id="licenseForm"
                        method="post"
                        action="${pageContext.request.contextPath}/license"
                    >
                        <c:if test="${licenseError != null}">
                            <p class="pf-c-form__helper-text pf-m-error" id="licenseError">
                                <i class="fas fa-exclamation-circle pf-c-form__helper-text-icon"></i>
                                <fmt:message key="licensepage.error.${licenseError}" bundle="${licensepage}" />
                            </p>
                        </c:if>
                        <div class="pf-form__group">
                            <label class="pf-c-form__label-text" for="licenseCode">
                                <fmt:message key="licensepage.code" bundle="${licensepage}" />
                            </label>
                            <textarea id="licenseCode" name="licenseCode" class="pf-c-form-control license-code" autofocus spellcheck="false"></textarea>
                        </div>
                        <div class="pf-c-form__group pf-m-action">
                            <button class="pf-c-button pf-m-primary pf-m-block" type="submit">
                                <fmt:message key="licensepage.register" bundle="${licensepage}" />
                            </button>
                        </div>
                    </form>
                </div>
            </main>

            <footer class="pf-c-login__footer">
                <p class="obrand_loginPageSubtitle"></p>
            </footer>
        </div>
    </div>
    <script src="license.js" type="text/javascript"></script>
</body>
</html>
