# SAML Authentication with Spring Cloud Gateway

A production-ready solution for implementing SAML 2.0 authentication with Spring Cloud Gateway using a separate authentication service pattern.

## 🏗️ Architecture

```
┌─────────────┐      ┌──────────────────┐      ┌─────────────────────┐
│   Client    │─────▶│  Spring Cloud    │─────▶│  Backend Service    │
│  (Browser)  │      │    Gateway       │      │    (Protected)      │
└─────────────┘      │   (Reactive)     │      └─────────────────────┘
       │             └──────────────────┘
       │                     │
       │                     │ (Auth)
       │                     ▼
       │             ┌──────────────────┐
       └────────────▶│   SAML Auth      │
                     │    Service       │
                     │  (Servlet-based) │
                     └──────────────────┘
                             │
                             │
                     ┌───────▼──────────┐
                     │   SAML IdP       │
                     │  (Okta, Azure,   │
                     │   Keycloak, etc) │
                     └──────────────────┘
```

## ✨ Features

- ✅ **Separate Authentication Service**: SAML authentication handled by dedicated servlet-based service
- ✅ **Reactive Gateway**: High-performance Spring Cloud Gateway for routing
- ✅ **JWT Token Flow**: SAML assertions converted to JWT tokens for stateless authentication
- ✅ **Session Sharing**: Redis-based session management across services
- ✅ **CVE-Free**: Uses latest secure versions (as of October 2025)
  - Spring Boot 3.3.15
  - Spring Cloud Gateway 4.1.11 (from Spring Cloud 2023.0.8)
  - Spring Security 6.3.8
- ✅ **Production Ready**: Docker Compose setup with health checks
- ✅ **Security Hardened**: CVE-2025-41243 and CVE-2025-41235 mitigations applied

## 📋 Prerequisites

- Java 17 or higher
- Maven 3.6+
- Docker and Docker Compose (for containerized deployment)
- SAML Identity Provider (Okta, Azure AD, Keycloak, etc.)

## 🚀 Quick Start

### 1. Configure Your SAML Identity Provider

You need to register your application with your SAML IdP. You'll need:

- **Entity ID**: `http://localhost:8081/saml2/service-provider-metadata/okta`
- **Assertion Consumer Service (ACS) URL**: `http://localhost:8081/login/saml2/sso/okta`
- **Single Logout URL**: `http://localhost:8081/logout/saml2/slo`

#### Example: Okta Configuration

1. Log in to Okta Admin Console
2. Go to Applications → Create App Integration
3. Select SAML 2.0
4. Enter app name and click Next
5. Configure SAML Settings:
   - **Single sign on URL**: `http://localhost:8081/login/saml2/sso/okta`
   - **Audience URI (SP Entity ID)**: `http://localhost:8081/saml2/service-provider-metadata/okta`
6. Configure Attribute Statements (optional):
   - `email` → `user.email`
   - `firstName` → `user.firstName`
   - `lastName` → `user.lastName`
   - `name` → `user.displayName`
7. Finish and copy the Metadata URL

### 2. Configure Environment Variables

Create a `.env` file in the project root:

```bash
# SAML Configuration
SAML_IDP_METADATA_URI=https://your-okta-domain.okta.com/app/your-app-id/sso/saml/metadata
SAML_SP_ENTITY_ID=http://localhost:8081/saml2/service-provider-metadata/okta
SAML_ACS_URL=http://localhost:8081/login/saml2/sso/okta

# JWT Secret (generate a strong random secret for production)
JWT_SECRET=YourVerySecureSecretKeyHerePleaseChangeThis1234567890ABCDEF

# Redis (optional)
REDIS_PASSWORD=
```

### 3. Build and Run

#### Using Docker Compose (Recommended)

```bash
# Build and start all services
docker-compose up --build

# Or run in detached mode
docker-compose up --build -d

# View logs
docker-compose logs -f

# Stop services
docker-compose down
```

#### Using Maven (Local Development)

```bash
# Terminal 1: Start Redis
docker run -d -p 6379:6379 redis:7-alpine

# Terminal 2: Start SAML Auth Service
cd saml-auth-service
mvn spring-boot:run

# Terminal 3: Start Gateway Service
cd gateway-service
mvn spring-boot:run
```

### 4. Test the Setup

1. **Access the gateway**: http://localhost:8080
2. **Trigger authentication**: Navigate to a protected route
3. **SAML Login**: You'll be redirected to your IdP
4. **Authenticate**: Log in with your IdP credentials
5. **JWT Token**: After successful authentication, you'll receive a JWT token
6. **Access Protected Resources**: Use the JWT token in subsequent requests

## 🔒 Authentication Flow

1. **Client** requests protected resource → **Gateway**
2. **Gateway** detects no JWT token → redirects to SAML Auth Service
3. **SAML Auth Service** initiates SAML authentication → redirects to IdP
4. **User** authenticates with IdP
5. **IdP** sends SAML assertion → SAML Auth Service
6. **SAML Auth Service** validates assertion → generates JWT token
7. **Client** receives JWT token (via redirect/localStorage)
8. **Client** includes JWT in Authorization header for subsequent requests
9. **Gateway** validates JWT → forwards request to backend services

## 📁 Project Structure

```
saml-gateway-solution/
├── pom.xml                          # Parent POM with dependency management
├── docker-compose.yml               # Docker Compose configuration
├── .env                             # Environment variables (create this)
├── gateway-service/                 # Spring Cloud Gateway (Reactive)
│   ├── pom.xml
│   ├── Dockerfile
│   └── src/
│       └── main/
│           ├── java/com/example/gateway/
│           │   ├── GatewayApplication.java
│           │   └── filter/
│           │       └── JwtAuthenticationFilter.java
│           └── resources/
│               └── application.yml
└── saml-auth-service/               # SAML Authentication Service (Servlet)
    ├── pom.xml
    ├── Dockerfile
    └── src/
        └── main/
            ├── java/com/example/auth/
            │   ├── SamlAuthApplication.java
            │   ├── config/
            │   │   └── SecurityConfig.java
            │   ├── controller/
            │   │   └── AuthController.java
            │   └── service/
            │       └── JwtTokenService.java
            └── resources/
                └── application.yml
```

## 🛡️ Security Considerations

### CVE Mitigations

This solution addresses recent CVEs:

1. **CVE-2025-41243** (Critical): Gateway actuator endpoint disabled
   - `management.endpoints.web.exposure.include` does NOT include `gateway`
   
2. **CVE-2025-41235** (High): Forwarded headers disabled by default
   - `spring.cloud.gateway.forwarded.enabled=false`
   - `spring.cloud.gateway.x-forwarded.enabled=false`

### Best Practices Applied

- ✅ Non-root Docker containers
- ✅ Health checks for all services
- ✅ Secure JWT secret management via environment variables
- ✅ Redis session store for distributed deployments
- ✅ HTTPS should be used in production (configure reverse proxy)
- ✅ Short JWT expiration times (1 hour default)
- ✅ Proper CORS configuration

## 🔧 Configuration

### Gateway Service (`gateway-service/src/main/resources/application.yml`)

Key configurations:
- **Routes**: Define which paths go to which services
- **JWT Secret**: Must match SAML auth service
- **Redis**: Session storage configuration
- **CORS**: Configure allowed origins

### SAML Auth Service (`saml-auth-service/src/main/resources/application.yml`)

Key configurations:
- **SAML IdP Metadata URI**: Your identity provider's metadata URL
- **Entity ID**: Your service provider identifier
- **ACS URL**: Where IdP sends SAML responses
- **JWT Secret**: Must match gateway service
- **Session Timeout**: SAML session duration

## 🧪 Testing

### Manual Testing

1. **Health Checks**:
```bash
curl http://localhost:8080/actuator/health  # Gateway
curl http://localhost:8081/actuator/health  # SAML Auth
```

2. **Trigger SAML Login**:
```bash
curl -L http://localhost:8080/api/protected
```

3. **Get User Info** (after authentication):
```bash
curl -H "Authorization: Bearer <your-jwt-token>" \
     http://localhost:8081/auth/userinfo
```

### Using Postman/Insomnia

1. Create a request to a protected endpoint
2. You'll be redirected to SAML login
3. Complete authentication in browser
4. Extract JWT token from response
5. Use JWT token in `Authorization: Bearer <token>` header

## 🚢 Production Deployment

### Important Changes for Production

1. **Use HTTPS Everywhere**
   - Configure TLS certificates
   - Update all URLs to use `https://`
   - Use a reverse proxy (nginx, Traefik, etc.)

2. **Secure JWT Secret**
   - Generate a strong random secret (256-bit minimum)
   - Store in secrets management system (AWS Secrets Manager, Azure Key Vault, etc.)
   - Rotate periodically

3. **Configure Trusted Proxies** (if behind load balancer)
```yaml
spring:
  cloud:
    gateway:
      forwarded:
        enabled: true
      trusted-proxies: "10\\.0\\.0\\..*"  # Your proxy IP range
```

4. **Enable HTTPS in SAML Configuration**
```bash
SAML_SP_ENTITY_ID=https://your-domain.com/saml2/service-provider-metadata/okta
SAML_ACS_URL=https://your-domain.com/login/saml2/sso/okta
```

5. **Scale with Redis Cluster**
   - Use Redis Cluster or Sentinel for high availability
   - Configure connection pooling

6. **Monitor and Log**
   - Enable application metrics
   - Configure log aggregation
   - Set up alerts for authentication failures

## 🐛 Troubleshooting

### SAML Authentication Fails

**Problem**: Redirect loop or authentication error

**Solutions**:
- Verify IdP metadata URL is accessible
- Check Entity ID matches IdP configuration
- Ensure ACS URL is correctly registered with IdP
- Check firewall rules allow IdP to reach ACS URL
- Review logs: `docker-compose logs saml-auth-service`

### JWT Token Invalid

**Problem**: 401 Unauthorized from gateway

**Solutions**:
- Verify JWT secret matches in both services
- Check token hasn't expired
- Ensure clock synchronization between services
- Test token at https://jwt.io

### Redis Connection Issues

**Problem**: Sessions not persisting

**Solutions**:
- Check Redis is running: `docker ps | grep redis`
- Verify network connectivity: `docker-compose exec saml-auth-service ping redis`
- Check Redis logs: `docker-compose logs redis`

## 📚 Additional Resources

- [Spring Security SAML Documentation](https://docs.spring.io/spring-security/reference/servlet/saml2/login/overview.html)
- [Spring Cloud Gateway Documentation](https://docs.spring.io/spring-cloud-gateway/docs/current/reference/html/)
- [SAML 2.0 Specification](https://docs.oasis-open.org/security/saml/Post2.0/sstc-saml-tech-overview-2.0.html)

## 📝 License

This project is provided as an example implementation. Modify as needed for your use case.

## 🤝 Contributing

Feel free to submit issues or pull requests to improve this solution.

---

**Note**: This is a reference implementation. Always perform security audits and testing before deploying to production.
