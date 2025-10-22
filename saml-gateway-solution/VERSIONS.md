# Dependency Versions and Security Information

This document tracks the versions used in this project and their CVE status as of October 2025.

## Core Framework Versions

| Component | Version | CVE Status | Release Date |
|-----------|---------|------------|--------------|
| Spring Boot | 3.3.15 | ✅ No known CVEs | Sep 2025 |
| Spring Cloud | 2023.0.8 | ✅ No known CVEs | Sep 2025 |
| Spring Security | 6.3.8 | ✅ CVE-2025-22223, CVE-2025-22228 fixed | Mar 2025 |
| Spring Cloud Gateway | 4.1.11 (via Spring Cloud 2023.0.8) | ✅ CVE-2025-41235, CVE-2025-41243 fixed | Sep 2025 |

## Key Library Versions

| Library | Version | Purpose |
|---------|---------|---------|
| JJWT | 0.12.6 | JWT token generation and validation |
| OpenSAML | 5.x (via Spring Security) | SAML 2.0 support |
| Redis | 7-alpine | Session storage |
| Project Reactor | (via Spring WebFlux) | Reactive programming |

## Java Requirements

- **Minimum**: Java 17
- **Recommended**: Java 17 LTS or Java 21 LTS
- **Container Base**: eclipse-temurin:17-jre-alpine

## Security Mitigations Applied

### CVE-2025-41243 (Critical)
**Issue**: Spring Cloud Gateway Server WebFlux vulnerability allowing Spring Environment property modification

**Mitigation**:
- Gateway actuator endpoint **NOT** included in exposed endpoints
- `management.endpoints.web.exposure.include` does not contain `gateway`
- Secured actuator endpoints with authentication

**Configuration**:
```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics  # gateway explicitly excluded
```

### CVE-2025-41235 (High)
**Issue**: Spring Cloud Gateway forwards X-Forwarded-* and Forwarded headers from untrusted proxies

**Mitigation**:
- Forwarded headers disabled by default
- X-Forwarded-* headers disabled by default
- Trusted proxies must be explicitly configured if needed

**Configuration**:
```yaml
spring:
  cloud:
    gateway:
      forwarded:
        enabled: false
      x-forwarded:
        enabled: false
```

### CVE-2025-41253 (Moderate)
**Issue**: Exposure of environment variables and system properties via SpEL

**Mitigation**:
- Gateway actuator endpoint disabled (see CVE-2025-41243)
- No untrusted third-party route configuration
- Environment variables properly secured

## Historical CVEs (Resolved in Current Versions)

### Spring Security SAML
- **CVE-2020-5407** (Medium): Signature wrapping vulnerability
  - Fixed in Spring Security 5.2.4 and 5.3.2
  - Current version (6.3.8) includes this fix

## Version Update Strategy

### When to Update

1. **Security Updates**: Apply immediately when CVEs are announced
2. **Minor Versions**: Update within 1-2 weeks of release
3. **Major Versions**: Plan migration within 3-6 months

### Update Process

1. Check release notes and breaking changes
2. Update in development environment first
3. Run full test suite
4. Update staging environment
5. Monitor for issues
6. Deploy to production with rollback plan

### Monitoring

- Subscribe to Spring Security Advisories: https://spring.io/security
- Monitor Spring Cloud Gateway releases: https://github.com/spring-cloud/spring-cloud-gateway/releases
- Use dependency scanning tools (Snyk, OWASP Dependency-Check)

## Compatibility Matrix

| Spring Boot | Spring Cloud | Spring Security | Java Version |
|-------------|-------------|-----------------|--------------|
| 3.3.x | 2023.0.x | 6.3.x | 17, 21 |
| 3.2.x | 2023.0.x | 6.2.x | 17, 21 |
| 3.1.x | 2023.0.x | 6.1.x | 17 |

## Future Roadmap

### Planned Upgrades
- Spring Boot 3.4.x (when GA)
- Spring Cloud 2024.x (when released)
- Spring Security 6.4.x (evaluation)

### Version Support Policy
- Security patches: Applied within 24-48 hours
- Minor updates: Applied within 2 weeks
- Major updates: Planned migration with testing period

## Verification

To verify current versions in use:

```bash
# Check Maven dependency tree
mvn dependency:tree

# Check for security vulnerabilities
mvn org.owasp:dependency-check-maven:check

# Check for updates
mvn versions:display-dependency-updates
```

## Resources

- [Spring Boot Version History](https://github.com/spring-projects/spring-boot/wiki/Supported-Versions)
- [Spring Security Advisories](https://spring.io/security/)
- [Spring Cloud Release Train](https://spring.io/projects/spring-cloud#learn)
- [National Vulnerability Database](https://nvd.nist.gov/)

---

**Last Updated**: October 22, 2025
**Next Review**: November 22, 2025
