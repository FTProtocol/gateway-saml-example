# Testing Guide

This guide provides comprehensive testing instructions for the SAML Gateway solution.

## Table of Contents
- [Prerequisites](#prerequisites)
- [Unit Testing](#unit-testing)
- [Integration Testing](#integration-testing)
- [End-to-End Testing](#end-to-end-testing)
- [Security Testing](#security-testing)
- [Performance Testing](#performance-testing)

## Prerequisites

- Services running (see README.md Quick Start)
- SAML IdP configured and accessible
- JWT secret configured
- Test user accounts created in IdP

## Unit Testing

### Gateway Service

```bash
cd gateway-service
mvn test
```

Key test areas:
- JWT validation logic
- Filter chain execution
- Route configuration

### SAML Auth Service

```bash
cd saml-auth-service
mvn test
```

Key test areas:
- JWT token generation
- SAML configuration parsing
- Session management

## Integration Testing

### Test SAML Authentication Flow

1. **Initiate SAML Login**
```bash
curl -v -L http://localhost:8081/auth/login
```

Expected: Redirect to SAML IdP

2. **Complete Authentication** (in browser)
- Visit: http://localhost:8081/auth/login
- Complete SAML login with IdP
- Verify JWT token is returned

3. **Verify JWT Token**
```bash
# Replace <JWT_TOKEN> with actual token
curl -H "Authorization: Bearer <JWT_TOKEN>" \
     http://localhost:8081/auth/userinfo
```

Expected: User information in JSON format

### Test Gateway Routing

1. **Test Unauthenticated Request**
```bash
curl -v http://localhost:8080/api/test
```

Expected: 401 Unauthorized

2. **Test Authenticated Request**
```bash
# Replace <JWT_TOKEN> with actual token
curl -H "Authorization: Bearer <JWT_TOKEN>" \
     http://localhost:8080/api/test
```

Expected: Request routed to backend service

### Test Session Persistence

1. **Login via SAML**
2. **Check Redis for session**
```bash
docker exec -it saml-redis redis-cli
> KEYS *
> GET "spring:session:saml:sessions:<session-id>"
```

### Test Health Endpoints

```bash
# Gateway health
curl http://localhost:8080/actuator/health

# Auth service health
curl http://localhost:8081/actuator/health

# Expected response
{
  "status": "UP"
}
```

## End-to-End Testing

### Complete User Journey

1. **Access Protected Resource**
```bash
# In browser, navigate to:
http://localhost:8080/api/protected
```

2. **Automatic Redirect to SAML Login**
- Should redirect to SAML Auth Service
- Then redirect to IdP login page

3. **Authenticate with IdP**
- Enter credentials
- Complete MFA if required

4. **Receive JWT Token**
- Redirected back to application
- JWT token stored in localStorage or returned

5. **Access Resource with JWT**
```javascript
// In browser console
const token = localStorage.getItem('jwt_token');
fetch('http://localhost:8080/api/protected', {
  headers: {
    'Authorization': `Bearer ${token}`
  }
})
.then(res => res.json())
.then(data => console.log(data));
```

### Cross-Service Communication Test

```bash
# Test gateway -> auth service communication
curl http://localhost:8080/auth/health

# Test gateway -> backend service communication
curl -H "Authorization: Bearer <JWT_TOKEN>" \
     http://localhost:8080/api/status
```

## Security Testing

### JWT Security Tests

1. **Test Invalid JWT**
```bash
curl -H "Authorization: Bearer invalid.jwt.token" \
     http://localhost:8080/api/test
```

Expected: 401 Unauthorized

2. **Test Expired JWT**
```bash
# Wait for JWT to expire (default: 1 hour)
# Or manually create expired token for testing
curl -H "Authorization: Bearer <EXPIRED_TOKEN>" \
     http://localhost:8080/api/test
```

Expected: 401 Unauthorized

3. **Test Missing Authorization Header**
```bash
curl http://localhost:8080/api/test
```

Expected: 401 Unauthorized

### SAML Security Tests

1. **Test Invalid SAML Response**
```bash
# Attempt to POST invalid SAML response
curl -X POST http://localhost:8081/login/saml2/sso/okta \
     -H "Content-Type: application/x-www-form-urlencoded" \
     -d "SAMLResponse=invalid"
```

Expected: Authentication failure

2. **Test Replay Attack Protection**
- Complete SAML login
- Capture SAML response
- Attempt to replay the same response
Expected: Rejected (assertion ID already used)

### CVE Mitigation Tests

1. **Test CVE-2025-41243 Mitigation**
```bash
# Attempt to access gateway actuator endpoint
curl http://localhost:8080/actuator/gateway/routes
```

Expected: 404 Not Found (endpoint not exposed)

2. **Test CVE-2025-41235 Mitigation**
```bash
# Attempt to inject X-Forwarded headers
curl -H "X-Forwarded-For: 1.2.3.4" \
     http://localhost:8080/api/test
```

Expected: Headers ignored (forwarded headers disabled)

## Performance Testing

### Load Testing with Apache Bench

1. **Test Gateway Throughput**
```bash
# Install Apache Bench (ab)
apt-get install apache2-utils  # Debian/Ubuntu
brew install httpd              # macOS

# Run load test
ab -n 1000 -c 10 \
   -H "Authorization: Bearer <JWT_TOKEN>" \
   http://localhost:8080/api/test
```

2. **Test SAML Auth Service**
```bash
ab -n 100 -c 5 http://localhost:8081/actuator/health
```

### Stress Testing

```bash
# Increase concurrent connections gradually
for connections in 10 50 100 200; do
  echo "Testing with $connections concurrent connections..."
  ab -n 1000 -c $connections \
     -H "Authorization: Bearer <JWT_TOKEN>" \
     http://localhost:8080/api/test
done
```

### Redis Performance

```bash
# Connect to Redis
docker exec -it saml-redis redis-cli

# Check memory usage
> INFO memory

# Check session count
> DBSIZE

# Monitor operations
> MONITOR
```

## Automated Testing Script

Save this as `test-suite.sh`:

```bash
#!/bin/bash

set -e

echo "======================================"
echo "Running SAML Gateway Test Suite"
echo "======================================"

# Colors for output
GREEN='\033[0;32m'
RED='\033[0;31m'
NC='\033[0m' # No Color

# Test counter
TESTS_PASSED=0
TESTS_FAILED=0

# Helper function
test_endpoint() {
    local name=$1
    local url=$2
    local expected_code=$3
    local headers=$4
    
    echo -n "Testing $name... "
    
    if [ -n "$headers" ]; then
        response_code=$(curl -s -o /dev/null -w "%{http_code}" -H "$headers" "$url")
    else
        response_code=$(curl -s -o /dev/null -w "%{http_code}" "$url")
    fi
    
    if [ "$response_code" -eq "$expected_code" ]; then
        echo -e "${GREEN}PASSED${NC} (HTTP $response_code)"
        TESTS_PASSED=$((TESTS_PASSED + 1))
    else
        echo -e "${RED}FAILED${NC} (Expected: $expected_code, Got: $response_code)"
        TESTS_FAILED=$((TESTS_FAILED + 1))
    fi
}

# Health checks
test_endpoint "Gateway Health" "http://localhost:8080/actuator/health" 200
test_endpoint "Auth Service Health" "http://localhost:8081/actuator/health" 200

# Security tests
test_endpoint "Gateway Actuator Protected" "http://localhost:8080/actuator/gateway/routes" 404
test_endpoint "Protected Route Without Auth" "http://localhost:8080/api/test" 401

# Results
echo ""
echo "======================================"
echo "Test Results"
echo "======================================"
echo -e "Passed: ${GREEN}$TESTS_PASSED${NC}"
echo -e "Failed: ${RED}$TESTS_FAILED${NC}"
echo "Total: $((TESTS_PASSED + TESTS_FAILED))"
echo ""

if [ $TESTS_FAILED -eq 0 ]; then
    echo -e "${GREEN}All tests passed!${NC}"
    exit 0
else
    echo -e "${RED}Some tests failed!${NC}"
    exit 1
fi
```

Make it executable and run:
```bash
chmod +x test-suite.sh
./test-suite.sh
```

## Monitoring During Tests

### View Logs in Real-Time

```bash
# All services
docker-compose logs -f

# Specific service
docker-compose logs -f gateway-service
docker-compose logs -f saml-auth-service
```

### Monitor Resource Usage

```bash
# Docker stats
docker stats

# Detailed container info
docker-compose ps
docker inspect <container-name>
```

## Troubleshooting Test Failures

### Common Issues

1. **Services Not Healthy**
```bash
docker-compose ps
docker-compose logs
```

2. **SAML Configuration Issues**
- Verify IdP metadata URL is accessible
- Check Entity ID matches IdP configuration
- Ensure ACS URL is correct

3. **JWT Token Issues**
- Verify JWT secret matches in both services
- Check token expiration
- Validate token at https://jwt.io

4. **Redis Connection Issues**
```bash
docker-compose exec saml-auth-service nc -zv redis 6379
```

## Continuous Integration

### GitHub Actions Example

Create `.github/workflows/test.yml`:

```yaml
name: Test Suite

on: [push, pull_request]

jobs:
  test:
    runs-on: ubuntu-latest
    
    steps:
    - uses: actions/checkout@v2
    
    - name: Set up JDK 17
      uses: actions/setup-java@v2
      with:
        java-version: '17'
        distribution: 'temurin'
    
    - name: Build with Maven
      run: mvn clean install
    
    - name: Run tests
      run: mvn test
    
    - name: Start services
      run: docker-compose up -d
    
    - name: Wait for services
      run: sleep 30
    
    - name: Run integration tests
      run: ./test-suite.sh
    
    - name: Stop services
      run: docker-compose down
```

## Next Steps

After completing tests:
1. Review test coverage reports
2. Document any issues found
3. Update configurations as needed
4. Proceed to production deployment

---

**Note**: Always test in a safe environment before deploying to production.
