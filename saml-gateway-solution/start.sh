#!/bin/bash

# SAML Gateway Solution - Quick Start Script
# This script helps you get started quickly

set -e

echo "======================================"
echo "SAML Gateway Solution - Quick Start"
echo "======================================"
echo ""

# Check if .env file exists
if [ ! -f .env ]; then
    echo "⚠️  No .env file found. Creating from template..."
    cp .env.example .env
    echo "✅ Created .env file"
    echo ""
    echo "⚠️  IMPORTANT: Edit .env file and configure your SAML IdP settings!"
    echo "   Required: SAML_IDP_METADATA_URI"
    echo ""
    echo "Press Enter to continue after editing .env, or Ctrl+C to exit..."
    read
fi

# Check if Docker is running
if ! docker info > /dev/null 2>&1; then
    echo "❌ Docker is not running. Please start Docker and try again."
    exit 1
fi

echo "🐳 Docker is running"
echo ""

# Check if docker-compose is available
if ! command -v docker-compose &> /dev/null; then
    if ! docker compose version &> /dev/null; then
        echo "❌ docker-compose not found. Please install Docker Compose."
        exit 1
    else
        DOCKER_COMPOSE="docker compose"
    fi
else
    DOCKER_COMPOSE="docker-compose"
fi

echo "📦 Building and starting services..."
echo ""

# Build and start services
$DOCKER_COMPOSE up --build -d

echo ""
echo "⏳ Waiting for services to be healthy..."
echo ""

# Wait for services
sleep 10

# Check service health
MAX_ATTEMPTS=30
attempt=0

while [ $attempt -lt $MAX_ATTEMPTS ]; do
    if curl -sf http://localhost:8080/actuator/health > /dev/null 2>&1 && \
       curl -sf http://localhost:8081/actuator/health > /dev/null 2>&1; then
        echo ""
        echo "✅ All services are healthy!"
        break
    fi
    
    attempt=$((attempt+1))
    echo -n "."
    sleep 2
    
    if [ $attempt -eq $MAX_ATTEMPTS ]; then
        echo ""
        echo "⚠️  Services took longer than expected to start. Check logs:"
        echo "   $DOCKER_COMPOSE logs"
        exit 1
    fi
done

echo ""
echo "======================================"
echo "✅ Setup Complete!"
echo "======================================"
echo ""
echo "Services running:"
echo "  🌐 Gateway Service:    http://localhost:8080"
echo "  🔐 SAML Auth Service:  http://localhost:8081"
echo "  💾 Redis:              localhost:6379"
echo ""
echo "Next steps:"
echo "  1. Configure your SAML IdP with these URLs:"
echo "     - Entity ID: http://localhost:8081/saml2/service-provider-metadata/okta"
echo "     - ACS URL:   http://localhost:8081/login/saml2/sso/okta"
echo ""
echo "  2. Test the setup:"
echo "     - Visit: http://localhost:8080/api/test"
echo "     - You should be redirected to SAML login"
echo ""
echo "  3. View logs:"
echo "     - $DOCKER_COMPOSE logs -f"
echo ""
echo "  4. Stop services:"
echo "     - $DOCKER_COMPOSE down"
echo ""
echo "For more information, see README.md"
echo ""
