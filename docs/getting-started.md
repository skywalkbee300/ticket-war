# Ticket War 실행 가이드

## 준비

Git과 Docker Desktop 또는 Docker Engine 및 Docker Compose v2가 필요합니다. 저장소 루트에서 실행하세요. 애플리케이션을 컨테이너에서 빌드하므로 로컬에 Java나 Node.js를 별도로 설치할 필요는 없습니다.

## 실행

최초 실행 시 환경 파일을 만듭니다. 이미 `compose.local.env`가 있으면 기존 파일을 그대로 사용하세요.

```powershell
Copy-Item compose.local.env.example compose.local.env
```

macOS나 Linux에서는 `cp compose.local.env.example compose.local.env`를 사용하세요.

```sh
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml up -d --build
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml ps
```

브라우저에서 [http://localhost:18080](http://localhost:18080)에 접속하세요. 기동 상태는 [Gateway health](http://localhost:18080/health)에서 확인할 수 있습니다. 기본 설정은 로컬 샌드박스 결제를 사용하며 외부 결제 키는 필요하지 않습니다.

## 로그와 종료

```sh
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml logs -f
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml down
```

`down`은 데이터 볼륨을 보존합니다. 실제 설정을 담은 `compose.local.env`는 저장소에 커밋하지 마세요.
