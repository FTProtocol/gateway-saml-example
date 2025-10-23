# Architecture: SAML Auth Service Behind Gateway

## ✅ Recommended Architecture (Updated)

The SAML Auth Service sits **behind** the Gateway, which is the **only public endpoint**.

```
┌──────────────────────────────────────────────────────────────┐
│                          Internet                             │
└─────────────────────────┬────────────────────────────────────┘
                          │
                          │ ONLY Gateway is public
                          ▼
            ┌─────────────────────────────┐
            │  Spring Cloud Gateway       │
            │  (Port 8080 - Public)       │
            │                             │
            │  Routes:                    │
            │  /auth/**     → No JWT ✅   │
            │  /saml2/**    → No JWT ✅   │
            │  /login/**    → No JWT ✅   │
            │  /logout/**   → No JWT ✅   │
            │  /api/**      → JWT ⚠️      │
            └──────────┬──────────────────┘
                       │
                       │ Internal network only
                       ├────────────────┬─────────────────┐
                       ▼                ▼                 ▼
         ┌─────────────────────┐  ┌─────────┐   ┌──────────────┐
         │  SAML Auth Service  │  │  Redis  │   │   Backend    │
         │  (Internal/Private) │  │         │   │   Services   │
         └─────────────────────┘  └─────────┘   └──────────────┘
```

## Benefits of This Architecture

### 1. **Single Public Entry Point** 🎯
- Only Gateway exposed to internet
- Simplified DNS configuration
- Single SSL certificate needed
- Better for security and compliance

### 2. **Better Security** 🔒
- Auth service not directly accessible
- Reduced attack surface
- Gateway acts as security layer
- Easier network policies/firewall rules

### 3. **True Gateway Pattern** 🌐
- All traffic flows through gateway
- Centralized routing logic
- Consistent CORS handling
- Single point for rate limiting/monitoring

### 4. **Simpler SAML Configuration** 📝
- IdP configured with gateway URL only
- No need to expose auth service ports
- Cleaner URL structure for users

### 5. **Cost Effective in Cloud** 💰
- Auth service doesn't need public IP
- Can use internal App Service Environment
- Azure: Can use VNet integration
- AWS: Can use private subnets

## SAML Flow with Gateway

### Complete Authentication Flow

```
1. User requests protected resource
   User → https://gateway.com/api/data
   
2. Gateway checks for JWT - not found
   Gateway → 401 Unauthorized
   Gateway → Redirect to https://gateway.com/auth/login

3. User redirected to login
   User → https://gateway.com/auth/login
   Gateway → Forward to Auth Service (internal)
   
4. Auth Service initiates SAML
   Auth Service → Generate SAML AuthnRequest
   Auth Service → Redirect to IdP
   
5. User authenticates with IdP
   User → https://idp.com/sso
   User → Enters credentials
   
6. IdP sends SAML response to Gateway
   IdP → POST https://gateway.com/login/saml2/sso/okta
   (Contains SAML assertion)
   
7. Gateway forwards to Auth Service
   Gateway → POST to Auth Service (internal)
   (No JWT validation on this route)
   
8. Auth Service validates SAML
   Auth Service → Validate signature
   Auth Service → Validate assertions
   Auth Service → Extract user attributes
   Auth Service → Generate JWT token
   
9. User receives JWT token
   Auth Service → Redirect with JWT
   User → Stores JWT (localStorage/cookie)
   
10. User accesses protected resource with JWT
    User → https://gateway.com/api/data
    Header: Authorization: Bearer <JWT>
    Gateway → Validate JWT ✅
    Gateway → Forward to Backend Service
```

## Configuration Details

### Gateway Routes Configuration

The key is to have **separate route definitions** with different security requirements:

```yaml
spring:
  cloud:
    gateway:
      routes:
        # Public SAML routes - NO JWT required
        - id: saml_auth_routes
          uri: http://saml-auth-service:8081
          predicates:
            - Path=/auth/**,/saml2/**,/login/**,/logout/**
          filters:
            - PreserveHostHeader
            - RemoveRequestHeader=Cookie
        
        # Protected API routes - JWT required
        - id: backend_api
          uri: http://backend-service:8082
          predicates:
            - Path=/api/**
          filters:
            - name: JwtAuthenticationFilter
            - RewritePath=/api/(?<segment>.*), /${segment}
```

### SAML URLs Configuration

**CRITICAL**: Configure your IdP with **Gateway URLs**, not Auth Service URLs:

| Setting | Value | Notes |
|---------|-------|-------|
| **Entity ID** | `https://gateway.com/saml2/service-provider-metadata/okta` | Gateway URL |
| **ACS URL** | `https://gateway.com/login/saml2/sso/okta` | Gateway URL |
| **Single Logout URL** | `https://gateway.com/logout/saml2/slo` | Gateway URL |
| **Audience** | `https://gateway.com` | Gateway domain |

### Auth Service Configuration

The Auth Service needs to know it's behind a gateway:

```yaml
# Auth Service knows SAML responses come through gateway
spring:
  security:
    saml2:
      relyingparty:
        registration:
          okta:
            entity-id: ${SAML_SP_ENTITY_ID:https://gateway.com/saml2/service-provider-metadata/okta}
            acs:
              location: ${SAML_ACS_URL:https://gateway.com/login/saml2/sso/okta}

# Gateway URL for redirects after authentication
gateway:
  url: ${GATEWAY_URL:https://gateway.com}
```

## Azure Deployment (Revised)

### Option 1: Two App Services (Both Private) ✅ BEST

```bash
# Gateway - Public App Service
az webapp create \
    --name my-gateway \
    --resource-group rg \
    --plan plan \
    --runtime "JAVA:17-java17"

# Auth Service - Private App Service with VNet integration
az webapp create \
    --name my-auth \
    --resource-group rg \
    --plan plan \
    --runtime "JAVA:17-java17"

# Integrate auth service with VNet (private)
az webapp vnet-integration add \
    --name my-auth \
    --resource-group rg \
    --vnet MyVNet \
    --subnet PrivateSubnet

# Configure Gateway to route to Auth Service internal URL
az webapp config appsettings set \
    --name my-gateway \
    --resource-group rg \
    --settings SAML_AUTH_SERVICE_URL="http://my-auth.internal"
```

**URLs**:
- Gateway (Public): `https://my-gateway.azurewebsites.net`
- Auth Service (Private): Internal only, accessed through Gateway
- IdP Configuration: Use `https://my-gateway.azurewebsites.net` for all SAML URLs

### Option 2: Azure Container Apps (Recommended for Microservices)

```bash
# Create Container Apps Environment
az containerapp env create \
    --name saml-env \
    --resource-group rg \
    --location eastus

# Deploy Gateway (public ingress)
az containerapp create \
    --name gateway \
    --resource-group rg \
    --environment saml-env \
    --image myregistry.azurecr.io/gateway:latest \
    --ingress external \
    --target-port 8080

# Deploy Auth Service (internal ingress only)
az containerapp create \
    --name auth \
    --resource-group rg \
    --environment saml-env \
    --image myregistry.azurecr.io/auth:latest \
    --ingress internal \
    --target-port 8081
```

**Benefits**:
- Auth service automatically internal-only
- Better for microservices
- Auto-scaling
- Lower costs at scale

### Option 3: Azure Kubernetes Service (Enterprise)

```yaml
# gateway-deployment.yaml
apiVersion: v1
kind: Service
metadata:
  name: gateway-service
spec:
  type: LoadBalancer  # Public
  ports:
  - port: 80
    targetPort: 8080

---
# auth-deployment.yaml
apiVersion: v1
kind: Service
metadata:
  name: auth-service
spec:
  type: ClusterIP  # Internal only
  ports:
  - port: 8081
```

## Network Security

### Azure Network Security Group Rules

```bash
# Gateway NSG - Allow HTTP/HTTPS
az network nsg rule create \
    --resource-group rg \
    --nsg-name gateway-nsg \
    --name allow-https \
    --priority 100 \
    --direction Inbound \
    --access Allow \
    --protocol Tcp \
    --destination-port-ranges 443

# Auth Service NSG - Only allow traffic from Gateway
az network nsg rule create \
    --resource-group rg \
    --nsg-name auth-nsg \
    --name allow-from-gateway \
    --priority 100 \
    --direction Inbound \
    --access Allow \
    --protocol Tcp \
    --source-address-prefixes "10.0.1.0/24"  # Gateway subnet
    --destination-port-ranges 8081
```

## Monitoring and Debugging

### Check Traffic Flow

```bash
# 1. Test public Gateway access
curl https://gateway.azurewebsites.net/actuator/health

# 2. Test Gateway -> Auth Service routing (from within Gateway)
az webapp ssh --name my-gateway --resource-group rg
# Inside Gateway container:
curl http://auth-service:8081/actuator/health

# 3. View Gateway logs
az webapp log tail --name my-gateway --resource-group rg

# 4. View Auth Service logs
az webapp log tail --name my-auth --resource-group rg
```

### Test SAML Flow

1. **Initiate Login**:
   ```bash
   curl -L https://gateway.azurewebsites.net/auth/login
   ```

2. **Check Gateway Routes**:
   ```bash
   # Gateway should route /auth/** to auth service without JWT
   curl -v https://gateway.azurewebsites.net/auth/health
   # Should return 200 without Authorization header
   ```

3. **Test Protected Route**:
   ```bash
   # Should require JWT
   curl https://gateway.azurewebsites.net/api/test
   # Should return 401 Unauthorized
   ```

## Comparison: Before vs After

### ❌ Before (Two Public Services)

```
Internet
  │
  ├──────────────┬──────────────┐
  │              │              │
Gateway       Auth Service   Backend
(Public)      (Public)       (Public)
:8080         :8081          :8082
```

**Issues**:
- Multiple public endpoints to secure
- IdP must reach auth service directly
- More complex firewall rules
- Higher attack surface

### ✅ After (Gateway Only Public)

```
Internet
  │
  └─────────────┐
                │
            Gateway
           (Public)
            :8080
                │
    ┌───────────┼───────────┐
    │           │           │
Auth Service  Redis    Backend
(Private)              (Private)
 :8081
```

**Benefits**:
- Single public endpoint
- IdP only knows gateway
- Simpler security model
- Reduced costs

## Migration Guide

If you already deployed with both services public, here's how to migrate:

### Step 1: Update SAML Configuration

```yaml
# Update auth service application.yml
spring:
  security:
    saml2:
      relyingparty:
        registration:
          okta:
            # Change from auth service URL to gateway URL
            entity-id: https://gateway.azurewebsites.net/saml2/service-provider-metadata/okta
            acs:
              location: https://gateway.azurewebsites.net/login/saml2/sso/okta
```

### Step 2: Update IdP Configuration

In your IdP (Okta/Azure AD), update:
- Entity ID: Change to gateway URL
- ACS URL: Change to gateway URL
- Logout URL: Change to gateway URL

### Step 3: Update Gateway Routes

```yaml
# Ensure auth routes don't require JWT
spring:
  cloud:
    gateway:
      routes:
        - id: saml_auth_routes
          uri: http://saml-auth-service:8081
          predicates:
            - Path=/auth/**,/saml2/**,/login/**,/logout/**
          # NO JWT filter here!
```

### Step 4: Make Auth Service Private (Azure)

```bash
# Remove public access from auth service
az webapp config access-restriction add \
    --name my-auth \
    --resource-group rg \
    --rule-name gateway-only \
    --action Allow \
    --ip-address <gateway-outbound-ip>

# Or use VNet integration
az webapp vnet-integration add \
    --name my-auth \
    --resource-group rg \
    --vnet MyVNet \
    --subnet PrivateSubnet
```

### Step 5: Test

```bash
# Should work
curl https://gateway.azurewebsites.net/auth/login

# Should fail (if auth service is now private)
curl https://auth.azurewebsites.net/auth/login
```

## Summary

| Aspect | Auth Behind Gateway ✅ | Both Public ❌ |
|--------|----------------------|---------------|
| Public Endpoints | 1 (Gateway only) | 2 (Gateway + Auth) |
| SAML URL Config | Gateway URL | Auth Service URL |
| Network Security | Simpler | Complex |
| Attack Surface | Minimal | Larger |
| Cloud Costs | Lower | Higher |
| Scalability | Better | Good |
| Maintenance | Easier | Harder |

**Recommendation**: Always put the SAML Auth Service behind the Gateway. It's more secure, simpler, and follows microservices best practices.

---

**Updated**: October 22, 2025
**Architecture**: Gateway-centric with internal auth service
