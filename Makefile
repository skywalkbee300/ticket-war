.PHONY: help up down ps logs infra-up infra-down infra-logs compose-config msa-local-check msa-local-running-check msa-service-quality msa-db-ownership-check ecr-up ecr-down ecr-logs

ENV_LOCAL ?= compose.local.env
ENV_ECR ?= compose.ecr.env

COMPOSE_LOCAL = docker compose --env-file $(ENV_LOCAL) -f docker-compose.yml -f docker-compose.local.yml
COMPOSE_BASE_LOCAL = docker compose --env-file $(ENV_LOCAL) -f docker-compose.yml
COMPOSE_ECR = docker compose --env-file $(ENV_ECR) -f docker-compose.yml

help:
	@echo "make up         - Run full local stack (frontend/backend build + up)"
	@echo "make down       - Stop and remove full local stack"
	@echo "make ps         - Show local container status"
	@echo "make logs       - Follow logs for full local stack"
	@echo "make infra-up   - Start postgres and redis only"
	@echo "make infra-down - Stop postgres and redis only"
	@echo "make infra-logs - Follow postgres and redis logs"
	@echo "make compose-config - Validate docker compose config"
	@echo "make msa-local-check - Validate MSA local compose contract"
	@echo "make msa-local-running-check - Validate running local compose services"
	@echo "make msa-service-quality - Validate MSA service contracts"
	@echo "make msa-db-ownership-check - Validate shared DB ownership contract"
	@echo "make ecr-up     - Run remote images with local compose infra (requires compose.ecr.env)"
	@echo "make ecr-down   - Stop and remove ecr mode stack"
	@echo "make ecr-logs   - Follow logs for ecr mode stack"

up:
	$(COMPOSE_LOCAL) up -d --build

down:
	$(COMPOSE_LOCAL) down

ps:
	$(COMPOSE_LOCAL) ps

logs:
	$(COMPOSE_LOCAL) logs -f

infra-up:
	$(COMPOSE_BASE_LOCAL) up -d postgres redis

infra-down:
	$(COMPOSE_BASE_LOCAL) stop postgres redis

infra-logs:
	$(COMPOSE_BASE_LOCAL) logs -f postgres redis

compose-config:
	$(COMPOSE_LOCAL) config --quiet

msa-local-check:
	powershell -ExecutionPolicy Bypass -File scripts/msa-local/check-compose-local.ps1 -EnvFile $(ENV_LOCAL)

msa-local-running-check:
	powershell -ExecutionPolicy Bypass -File scripts/msa-local/check-compose-local.ps1 -EnvFile $(ENV_LOCAL) -CheckRunning

msa-service-quality:
	powershell -ExecutionPolicy Bypass -File scripts/msa/check-msa-service-quality.ps1

msa-db-ownership-check:
	powershell -ExecutionPolicy Bypass -File scripts/msa/check-shared-db-ownership.ps1

ecr-up:
	$(COMPOSE_ECR) up -d

ecr-down:
	$(COMPOSE_ECR) down

ecr-logs:
	$(COMPOSE_ECR) logs -f
