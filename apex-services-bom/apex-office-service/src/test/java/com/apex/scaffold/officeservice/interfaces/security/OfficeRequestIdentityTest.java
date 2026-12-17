package com.apex.scaffold.officeservice.interfaces.security;

import com.apex.scaffold.office.interfaces.security.AuthenticatedUser;
import com.apex.scaffold.office.interfaces.security.OfficeRequestIdentity;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import reactor.test.StepVerifier;

/**
 * 只允许从已认证的 Spring Security 包装中读取有效办公主体。
 *
 * @author Apex Team
 * @since 1.3.2
 */
class OfficeRequestIdentityTest {
    @Test
    void readsIdentityAtSubscription() {
        var identity = new AuthenticatedUser(100L, null, "tenant-fixture");
        var lookup = OfficeRequestIdentity.current();
        StepVerifier.create(lookup).verifyComplete();
        StepVerifier.create(lookup.contextWrite(ReactiveSecurityContextHolder.withAuthentication(
                        UsernamePasswordAuthenticationToken.authenticated(identity, null, List.of()))))
                .expectNext(identity)
                .verifyComplete();
    }

    @Test
    void rejectsUntrustedOrIncompleteIdentity() {
        var identity = new AuthenticatedUser(100L, null, "tenant-fixture");
        var lookup = OfficeRequestIdentity.current();
        StepVerifier.create(lookup.contextWrite(ReactiveSecurityContextHolder.withAuthentication(
                        UsernamePasswordAuthenticationToken.unauthenticated(identity, null))))
                .verifyComplete();
        for (Object candidate : List.of(
                "non-office-principal",
                new AuthenticatedUser(null, null, "tenant-fixture"),
                new AuthenticatedUser(0L, null, "tenant-fixture"),
                new AuthenticatedUser(100L, null, null),
                new AuthenticatedUser(100L, null, " "))) {
            StepVerifier.create(lookup.contextWrite(ReactiveSecurityContextHolder.withAuthentication(
                            UsernamePasswordAuthenticationToken.authenticated(candidate, null, List.of()))))
                    .verifyComplete();
        }
    }
}
