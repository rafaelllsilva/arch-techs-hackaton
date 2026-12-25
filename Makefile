TF = docker compose run --rm --no-deps terraform

.PHONY: up init plan api observability check down logs
up: init
	$(TF) apply -auto-approve

init:
	docker compose $(PROFILE) up -d --wait
	$(TF) init

plan: init
	$(TF) plan

api:
	docker compose up --build -d --wait orchestrator-api

observability: PROFILE = --profile observability
observability: up

check:
	sh infra/check.sh

down:
	docker compose --profile observability down

logs:
	docker compose --profile observability logs -f
