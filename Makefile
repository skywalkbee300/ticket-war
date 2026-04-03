.PHONY: help up down ps logs infra-up infra-down infra-logs ecr-up ecr-down ecr-logs

ENV_LOCAL ?= compose.local.env
ENV_ECR ?= compose.ecr.env

COMPOSE_LOCAL = docker compose --env-file $(ENV_LOCAL) -f docker-compose.yml -f docker-compose.local.yml
COMPOSE_BASE_LOCAL = docker compose --env-file $(ENV_LOCAL) -f docker-compose.yml
COMPOSE_ECR = docker compose --env-file $(ENV_ECR) -f docker-compose.yml

help:
	@echo "make up         - 로컬 소스로 frontend/backend 빌드 포함 전체 실행"
	@echo "make down       - 로컬 전체 중지/정리"
	@echo "make ps         - 로컬 컨테이너 상태 확인"
	@echo "make logs       - 로컬 전체 로그 확인"
	@echo "make infra-up   - postgres, redis만 실행"
	@echo "make infra-down - postgres, redis만 중지"
	@echo "make infra-logs - postgres, redis 로그 확인"
	@echo "make ecr-up     - 원격 이미지 실행 (compose.ecr.env 필요)"
	@echo "make ecr-down   - 원격 이미지 중지/정리"
	@echo "make ecr-logs   - 원격 이미지 로그 확인"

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

ecr-up:
	$(COMPOSE_ECR) up -d

ecr-down:
	$(COMPOSE_ECR) down

ecr-logs:
	$(COMPOSE_ECR) logs -f
