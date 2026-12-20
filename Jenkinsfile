pipeline {
    agent any

    options {
        timestamps()
        disableConcurrentBuilds()
        skipDefaultCheckout(true)
        buildDiscarder(logRotator(numToKeepStr: '10', daysToKeepStr: '30'))
        timeout(time: 90, unit: 'MINUTES')
    }

    environment {
        STACK_NETWORK = 'strawberries-net'
        GRADLE_IMAGE = 'gradle:8.14-jdk21'
        // Build images one by one: the stack must fit into Docker Desktop's default memory limit.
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
                        mkdir -p runtime-logs logs
                        chmod 777 runtime-logs logs
                    '''
                }
            }
        }

        stage('Tests') {
            steps {
                dir(env.STRAWBERRIES_WORKSPACE) {
                    sh '''
                        set -eu
                        echo ">>> Stopping previously deployed containers"
                        docker compose down --remove-orphans

                        echo ">>> Starting infrastructure for tests"
                        # Тестам сервисов нужны только БД product/order, Redis и RabbitMQ.
                        # Keycloak и user-db поднимаются на этапе Deploy: это сильно ускоряет Tests.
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
                            -e USER_DB_URL=jdbc:postgresql://user-db:5432/users-db \
                            -e USER_DB_USER=user_postgres_username \
                            -e USER_DB_PASSWORD=user_postgres_password \
                            -e REDIS_HOST=redis \
                            -e RABBITMQ_HOST=rabbitmq \
                            -e OIDC_ISSUER=http://localhost:8180/realms/strawberries \
                            -e OIDC_JWK_SET_URI=http://keycloak:8080/realms/strawberries/protocol/openid-connect/certs \
                            -e OIDC_TOKEN_URI=http://keycloak:8080/realms/strawberries/protocol/openid-connect/token \
                            -e OIDC_USERINFO_URI=http://keycloak:8080/realms/strawberries/protocol/openid-connect/userinfo \
                            -e OTEL_TRACES_ENDPOINT=http://localhost:4318/v1/traces \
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
                        for service in user-service product-service order-service cart-service gateway-service; do
                            echo ">>> Building $service"
                            docker compose build "$service"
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
                        services="gateway-service:9080 product-service:9081 user-service:9082 order-service:9083 cart-service:9085"
                        attempt=1
                        while [ "$attempt" -le 50 ]; do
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
                                docker compose ps
                                exit 0
                            fi
                            echo ">>> Waiting for services to become healthy ($attempt/50)"
                            attempt=$((attempt + 1))
                            sleep 3
                        done
                        echo ">>> Services did not become healthy in time"
                        docker compose ps
                        docker compose logs --tail=100
                        exit 1
                    '''
                }
            }
        }
    }

    post {
        success {
            echo 'Strawberries deployed: Gateway http://localhost:8080, Grafana http://localhost:3000, Keycloak http://localhost:8180'
        }
        failure {
            echo 'Pipeline failed. Check the stage logs above.'
        }
    }
}
