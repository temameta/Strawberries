pipeline {
    agent any

    options {
        timestamps()
        disableConcurrentBuilds()
        skipDefaultCheckout(true)
        buildDiscarder(logRotator(numToKeepStr: '10', daysToKeepStr: '30'))
        timeout(time: 90, unit: 'MINUTES')
    }

    parameters {
        booleanParam(
            name: 'RUN_TESTS',
            defaultValue: false,
            description: 'Запускать Gradle-тесты (медленно: поднимает Spring-контексты product/order/cart)'
        )
    }

    environment {
        // Демо-стек: gateway + product + order и только необходимая инфраструктура
        COMPOSE_FILE = 'docker-compose.demo.yml'
        STACK_NETWORK = 'strawberries-net'
        GRADLE_IMAGE = 'gradle:8.14-jdk21'
        APP_SERVICES = 'product-service order-service gateway-service'
        // Собираем образы последовательно, чтобы не перегружать CPU и память
        COMPOSE_PARALLEL_LIMIT = '1'
    }

    stages {
        stage('Checkout') {
            steps {
                dir(env.STRAWBERRIES_WORKSPACE) {
                    checkout scm
                }
            }
        }

        stage('Prepare') {
            steps {
                dir(env.STRAWBERRIES_WORKSPACE) {
                    sh '''
                        set -eu
                        echo "Workspace: $STRAWBERRIES_WORKSPACE"
                        docker version --format 'Docker client: {{.Client.Version}}, server: {{.Server.Version}}'
                        docker compose version
                        docker compose config -q
                        mkdir -p runtime-logs logs
                        chmod 777 runtime-logs logs
                        echo ">>> Stopping previously deployed containers"
                        docker compose down --remove-orphans
                    '''
                }
            }
        }

        stage('Tests') {
            when {
                expression { params.RUN_TESTS }
            }
            steps {
                dir(env.STRAWBERRIES_WORKSPACE) {
                    sh '''
                        set -eu
                        echo ">>> Starting infrastructure for tests"
                        docker compose up -d --wait product-db order-db redis rabbitmq

                        docker volume create strawberries-gradle-cache >/dev/null

                        echo ">>> Running Gradle tests"
                        docker run --rm \
                            --user root \
                            --network "$STACK_NETWORK" \
                            -v "$STRAWBERRIES_WORKSPACE:/workspace" \
                            -v strawberries-gradle-cache:/gradle-cache \
                            -w /workspace \
                            -e GRADLE_USER_HOME=/gradle-cache \
                            -e PRODUCT_DB_URL=jdbc:postgresql://product-db:5432/product-service \
                            -e PRODUCT_DB_USER=products-db-username \
                            -e PRODUCT_DB_PASSWORD=products-db-password \
                            -e ORDER_DB_URL=jdbc:postgresql://order-db:5432/order-service \
                            -e ORDER_DB_USER=orders-db-username \
                            -e ORDER_DB_PASSWORD=orders-db-password \
                            -e REDIS_HOST=redis \
                            -e RABBITMQ_HOST=rabbitmq \
                            -e OIDC_ISSUER=http://localhost:8180/realms/strawberries \
                            -e OIDC_JWK_SET_URI=http://keycloak:8080/realms/strawberries/protocol/openid-connect/certs \
                            -e OIDC_TOKEN_URI=http://keycloak:8080/realms/strawberries/protocol/openid-connect/token \
                            -e OIDC_USERINFO_URI=http://keycloak:8080/realms/strawberries/protocol/openid-connect/userinfo \
                            -e MANAGEMENT_TRACING_ENABLED=false \
                            -e MANAGEMENT_TRACING_EXPORT_ENABLED=false \
                            -e MANAGEMENT_ADDRESS=127.0.0.1 \
                            -e LOG_DIR=/tmp/strawberries-logs \
                            "$GRADLE_IMAGE" \
                            sh -c 'mkdir -p /tmp/strawberries-logs && gradle test --no-daemon --console=plain'

                        echo ">>> Stopping test infrastructure to free memory before image builds"
                        docker compose down --remove-orphans
                    '''
                }
            }
        }

        stage('Build images') {
            steps {
                dir(env.STRAWBERRIES_WORKSPACE) {
                    sh '''
                        set -eu
                        export DOCKER_BUILDKIT=1
                        for service in $APP_SERVICES; do
                            echo ">>> Building $service"
                            docker compose build "$service"
                        done
                    '''
                }
            }
        }

        stage('Pull images') {
            steps {
                dir(env.STRAWBERRIES_WORKSPACE) {
                    sh '''
                        set -eu
                        # Список внешних образов должен совпадать с docker-compose.demo.yml.
                        # Уже скачанные образы не трогаем, остальные тянем с повторами,
                        # чтобы пережить таймауты registry (например, quay.io в вузе).
                        images="postgres:18-alpine redis:7-alpine rabbitmq:4-management keycloak/keycloak:26.3.2 prom/prometheus:v3.5.0 grafana/grafana:12.1.0"
                        for image in $images; do
                            if docker image inspect "$image" >/dev/null 2>&1; then
                                echo ">>> Image already present: $image"
                                continue
                            fi
                            attempt=1
                            while ! docker pull "$image"; do
                                if [ "$attempt" -ge 4 ]; then
                                    echo ">>> Failed to pull $image after $attempt attempts"
                                    exit 1
                                fi
                                attempt=$((attempt + 1))
                                echo ">>> Pull failed, retry $attempt for $image in 5s"
                                sleep 5
                            done
                        done
                    '''
                }
            }
        }

        stage('Deploy') {
            steps {
                dir(env.STRAWBERRIES_WORKSPACE) {
                    sh '''
                        set -eu
                        docker compose up -d --remove-orphans
                        docker compose ps
                    '''
                }
            }
        }

        stage('Verify') {
            steps {
                dir(env.STRAWBERRIES_WORKSPACE) {
                    sh '''
                        set -eu
                        services="gateway-service:9080 product-service:9081 order-service:9083"
                        attempt=1
                        while [ "$attempt" -le 60 ]; do
                            all_ok=1
                            for svc in $services; do
                                name="${svc%%:*}"
                                port="${svc##*:}"
                                if ! docker compose exec -T "$name" \
                                        wget -q -T 10 -O /dev/null "http://127.0.0.1:$port/actuator/health" >/dev/null 2>&1; then
                                    all_ok=0
                                    break
                                fi
                            done
                            if [ "$all_ok" -eq 1 ]; then
                                echo ">>> All services are healthy"
                                break
                            fi
                            if [ "$attempt" -eq 60 ]; then
                                echo ">>> Services did not become healthy in time"
                                docker compose ps
                                docker compose logs --tail=100
                                exit 1
                            fi
                            echo ">>> Waiting for services to become healthy ($attempt/60)"
                            attempt=$((attempt + 1))
                            sleep 3
                        done

                        echo ">>> Smoke test: GraphQL products through gateway"
                        smoke=""
                        for smoke_attempt in 1 2 3; do
                            if smoke="$(docker compose exec -T gateway-service \
                                    wget -q -T 60 -O - \
                                    --header='Content-Type: application/json' \
                                    --post-data='{"query":"{ products(page: 0, size: 1) { totalElements } }"}' \
                                    http://127.0.0.1:8080/api/products/graphql 2>/dev/null)"; then
                                if [ -n "$smoke" ]; then
                                    break
                                fi
                            fi
                            smoke=""
                            echo ">>> Smoke attempt $smoke_attempt failed, retrying..."
                            sleep 3
                        done
                        if [ -z "$smoke" ]; then
                            echo ">>> Smoke test failed"
                            docker compose logs --tail=80 gateway-service product-service keycloak
                            exit 1
                        fi
                        echo "$smoke"
                        echo "$smoke" | grep -q '"totalElements"'
                        echo ">>> Gateway -> Keycloak -> product-service smoke test passed"

                        docker compose ps
                    '''
                }
            }
        }
    }

    post {
        success {
            echo 'Strawberries demo deployed: Gateway http://localhost:8080, Grafana http://localhost:3000 (admin / admin-dev-only), Prometheus http://localhost:9090'
        }
        failure {
            echo 'Pipeline failed. Check the stage logs above.'
        }
    }
}
