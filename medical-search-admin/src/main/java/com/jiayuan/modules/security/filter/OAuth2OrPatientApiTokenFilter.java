package com.jiayuan.modules.security.filter;

import com.jiayuan.modules.security.oauth2.Oauth2Filter;

import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;

/**
 * Allows either the existing OAuth2 user token or the configured shared API token.
 *
 * <p>The shared API token is checked first. If it is absent or invalid, the request
 * falls back to the normal OAuth2 authentication flow.</p>
 */
public class OAuth2OrPatientApiTokenFilter extends Oauth2Filter {

    private final PatientApiTokenFilter patientApiTokenFilter;

    public OAuth2OrPatientApiTokenFilter(PatientApiTokenFilter patientApiTokenFilter) {
        this.patientApiTokenFilter = patientApiTokenFilter;
    }

    @Override
    protected boolean onAccessDenied(ServletRequest request, ServletResponse response) throws Exception {
        if (patientApiTokenFilter.tryAuthenticate(request)) {
            return true;
        }

        return authenticateWithOAuth2(request, response);
    }

    /**
     * Kept as a separate method so the fallback behavior can be tested independently.
     */
    protected boolean authenticateWithOAuth2(ServletRequest request, ServletResponse response) throws Exception {
        return super.onAccessDenied(request, response);
    }
}
