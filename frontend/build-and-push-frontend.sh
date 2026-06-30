#!/bin/bash

# Build und Push Frontend zu AWS ECR

# Konfiguration
AWS_REGION="eu-north-1"
AWS_ACCOUNT_ID="009935184369"
ECR_REGISTRY="${AWS_ACCOUNT_ID}.dkr.ecr.${AWS_REGION}.amazonaws.com"
SERVICE_NAME="fokusflow-frontend"

# Farben für Output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

echo -e "${YELLOW}=== Building und Pushing Frontend zu ECR ===${NC}"
echo ""

# ECR Login
echo -e "${YELLOW}ECR Login...${NC}"
/usr/local/bin/aws ecr get-login-password --region ${AWS_REGION} | docker login --username AWS --password-stdin ${ECR_REGISTRY}

if [ $? -ne 0 ]; then
  echo -e "${RED}ECR Login fehlgeschlagen!${NC}"
  exit 1
fi

echo -e "${GREEN}✓ ECR Login erfolgreich!${NC}"
echo ""

# Baue das Frontend-Image
echo -e "${YELLOW}Building ${SERVICE_NAME}...${NC}"
docker build -t ${SERVICE_NAME}:latest -f ./Dockerfile .

if [ $? -ne 0 ]; then
  echo -e "${RED}✗ Build für ${SERVICE_NAME} fehlgeschlagen!${NC}"
  exit 1
fi

echo -e "${GREEN}✓ Build erfolgreich!${NC}"
echo ""

# Tag das Image für ECR
ECR_IMAGE="${ECR_REGISTRY}/${SERVICE_NAME}:latest"
echo -e "${YELLOW}Tagging ${SERVICE_NAME} als ${ECR_IMAGE}...${NC}"
docker tag ${SERVICE_NAME}:latest ${ECR_IMAGE}

if [ $? -ne 0 ]; then
  echo -e "${RED}✗ Tagging fehlgeschlagen!${NC}"
  exit 1
fi

echo -e "${GREEN}✓ Tagging erfolgreich!${NC}"
echo ""

# Push zum ECR
echo -e "${YELLOW}Pushing ${SERVICE_NAME} zu ECR...${NC}"
docker push ${ECR_IMAGE}

if [ $? -eq 0 ]; then
  echo ""
  echo -e "${GREEN}✓✓✓ Frontend erfolgreich zu ECR gepusht! ✓✓✓${NC}"
  echo ""
  echo -e "Image URL: ${GREEN}${ECR_IMAGE}${NC}"
else
  echo -e "${RED}✗ Push für ${SERVICE_NAME} fehlgeschlagen!${NC}"
  exit 1
fi
