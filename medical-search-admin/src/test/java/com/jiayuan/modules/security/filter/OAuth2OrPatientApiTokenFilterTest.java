package com.jiayuan.modules.security.filter;

import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class OAuth2OrPatientApiTokenFilterTest {

    @Test
    public void allowsRequestWithValidSharedApiTokenWithoutOAuth2() throws Exception {
        PatientApiTokenFilter apiTokenFilter = new PatientApiTokenFilter("expected-token");
        TestableOAuth2OrPatientApiTokenFilter filter =
                new TestableOAuth2OrPatientApiTokenFilter(apiTokenFilter);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(PatientApiTokenFilter.TOKEN_HEADER, "expected-token");

        assertTrue(filter.authorize(request, new MockHttpServletResponse()));
        assertFalse(filter.isOAuth2Called());
        assertEquals(PatientApiTokenFilter.API_CLIENT_NAME,
                request.getAttribute(PatientApiTokenFilter.API_CLIENT_ATTRIBUTE));
    }

    @Test
    public void fallsBackToOAuth2WhenSharedApiTokenIsMissing() throws Exception {
        TestableOAuth2OrPatientApiTokenFilter filter =
                new TestableOAuth2OrPatientApiTokenFilter(new PatientApiTokenFilter("expected-token"));
        filter.setOAuth2Result(true);

        assertTrue(filter.authorize(new MockHttpServletRequest(), new MockHttpServletResponse()));
        assertTrue(filter.isOAuth2Called());
    }

    @Test
    public void fallsBackToOAuth2WhenSharedApiTokenIsInvalid() throws Exception {
        TestableOAuth2OrPatientApiTokenFilter filter =
                new TestableOAuth2OrPatientApiTokenFilter(new PatientApiTokenFilter("expected-token"));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(PatientApiTokenFilter.TOKEN_HEADER, "wrong-token");
        filter.setOAuth2Result(false);

        assertFalse(filter.authorize(request, new MockHttpServletResponse()));
        assertTrue(filter.isOAuth2Called());
    }

    private static class TestableOAuth2OrPatientApiTokenFilter extends OAuth2OrPatientApiTokenFilter {

        private boolean oauth2Called;
        private boolean oauth2Result;

        private TestableOAuth2OrPatientApiTokenFilter(PatientApiTokenFilter patientApiTokenFilter) {
            super(patientApiTokenFilter);
        }

        @Override
        protected boolean authenticateWithOAuth2(ServletRequest request, ServletResponse response) {
            oauth2Called = true;
            return oauth2Result;
        }

        private boolean authorize(ServletRequest request, ServletResponse response) throws Exception {
            return super.onAccessDenied(request, response);
        }

        private boolean isOAuth2Called() {
            return oauth2Called;
        }

        private void setOAuth2Result(boolean oauth2Result) {
            this.oauth2Result = oauth2Result;
        }
    }
}
