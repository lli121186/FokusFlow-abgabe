#!/bin/bash

# Schnelle Build- und Push-Skript für einzelne Services
# Verwendung: ./build-single-service.sh <service-name>

if [ -z "$1" ]; then
  echo "Verwendung: $0 <service-name>"
  echo ""
  echo "Verfügbare Services:"
  echo "  - auth-service"
  echo "  - gateway-service"
  echo "  - analytics-service"
  echo "  - notification-service"
  echo "  - preferences-service"
  echo "  - reflection-service"
  echo "  - focus-service"
  echo "  - planner-service"
  exit 1
fi

SERVICE=$1
AWS_REGION="eu-north-1"
AWS_ACCOUNT_ID="009935184369"
ECR_REGISTRY="${AWS_ACCOUNT_ID}.dkr.ecr.${AWS_REGION}.amazonaws.com"

# Farben
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

echo -e "${YELLOW}=== Building ${SERVICE} ===${NC}"

# Überprüfe, ob der Service existiert
if [ ! -f "./${SERVICE}/Dockerfile" ]; then
  echo -e "${RED}Service ${SERVICE} nicht gefunden!${NC}"
  exit 1
fi

# Baue das Image
echo -e "${YELLOW}Building Docker image...${NC}"
docker build -t ${SERVICE}:latest -f ./${SERVICE}/Dockerfile .

if [ $? -ne 0 ]; then
  echo -e "${RED}Build fehlgeschlagen!${NC}"
  exit 1
fi

echo -e "${GREEN}Build erfolgreich!${NC}"

# Tag für ECR
ECR_IMAGE="${ECR_REGISTRY}/${SERVICE}:latest"
echo -e "${YELLOW}Tagging als ${ECR_IMAGE}...${NC}"
docker tag ${SERVICE}:latest ${ECR_IMAGE}

# Login zu ECR (falls nicht bereits angemeldet)
echo -e "${YELLOW}Überprüfe ECR-Anmeldung...${NC}"
/usr/local/bin/aws ecr get-login-password --region ${AWS_REGION} | docker login --username AWS --password-stdin ${ECR_REGISTRY} 2>/dev/null

# Push zu ECR
echo -e "${YELLOW}Pushing zu ECR...${NC}"
docker push ${ECR_IMAGE}

if [ $? -eq 0 ]; then
  echo -e "${GREEN}${SERVICE} erfolgreich gepusht zu ${ECR_IMAGE}${NC}"
else
  echo -e "${RED}Push fehlgeschlagen!${NC}"
  exit 1
fi
