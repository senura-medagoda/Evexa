pipeline {
    agent any

    options {
        timestamps()
        timeout(time: 90, unit: 'MINUTES')
        disableConcurrentBuilds()
        buildDiscarder(logRotator(numToKeepStr: '15'))
    }

    // Jenkins is on your laptop, so GitHub cannot call it. Ask GitHub for changes every ~5 minutes instead.
    triggers {
        pollSCM('H/5 * * * *')
    }

    environment {
        IMAGE_NAME = 'evexa-backend'
        FRONTEND_IMAGE = 'evexa-frontend'
        TRIVY_IMAGE = 'aquasec/trivy@sha256:6c905f47039ccead7e05e9c452b9a880e02d5a410d7eb6b70fa71fd9f7f54a36'
        TESTCONTAINERS_HOST_OVERRIDE = 'host.docker.internal'

        // AWS deployment settings
        AWS_REGION = 'ap-south-1'
        ECR_REGISTRY = '084769708739.dkr.ecr.ap-south-1.amazonaws.com'
        AWS_CLI_IMAGE = 'amazon/aws-cli:2.22.35'
    }

    stages {

        stage('Prepare') {
            steps {
                sh 'java -version'
                sh 'docker version --format "client {{.Client.Version}}, server {{.Server.Version}}"'
                dir('backend') {
                    sh 'chmod +x mvnw'
                }
            }
        }

        stage('Build and test') {
            steps {
                dir('backend') {
                    // clean = start fresh, verify = compile + unit tests + integration tests + coverage report
                    sh './mvnw -B -ntp clean verify'
                }
            }
            post {
                always {
                    junit allowEmptyResults: true,
                          testResults: 'backend/target/surefire-reports/TEST-*.xml, backend/target/failsafe-reports/TEST-*.xml'
                    script {
                        if (fileExists('backend/target/site/jacoco/jacoco.xml')) {
                            recordCoverage tools: [[parser: 'JACOCO', pattern: 'backend/target/site/jacoco/jacoco.xml']]
                            archiveArtifacts artifacts: 'backend/target/site/jacoco/**', allowEmptyArchive: true
                        }
                    }
                }
            }
        }

        stage('Build Docker image') {
            steps {
                dir('backend') {
                    // CHANGED: --build-arg OS_UPDATE_STAMP makes Docker re-run the OS security update each day
                    sh 'docker build --pull --build-arg OS_UPDATE_STAMP=$(date +%F) -t ${IMAGE_NAME}:${BUILD_NUMBER} -t ${IMAGE_NAME}:latest .'
                }
            }
        }

        stage('Smoke test the image') {
            steps {
                sh 'bash ci/smoke-test.sh ${IMAGE_NAME}:${BUILD_NUMBER}'
            }
        }

        stage('Frontend: unit tests') {
            steps {
                // Runs "npm ci" and the Angular tests inside Docker, so Jenkins needs no Node installed.
                dir('frontend') {
                    sh 'docker build --target test -t ${FRONTEND_IMAGE}-test:${BUILD_NUMBER} .'
                }
            }
            post {
                always {
                    sh 'docker rmi ${FRONTEND_IMAGE}-test:${BUILD_NUMBER} || true'
                }
            }
        }

        stage('Frontend: build image') {
            steps {
                dir('frontend') {
                    sh 'docker build --pull --build-arg OS_UPDATE_STAMP=$(date +%F) -t ${FRONTEND_IMAGE}:${BUILD_NUMBER} -t ${FRONTEND_IMAGE}:latest .'
                }
            }
        }

        stage('Frontend: smoke test') {
            steps {
                sh '''
                    docker rm -f evexa-fe-smoke >/dev/null 2>&1 || true
                    docker run -d --name evexa-fe-smoke ${FRONTEND_IMAGE}:${BUILD_NUMBER}
                    for i in $(seq 1 15); do
                        if docker exec evexa-fe-smoke wget -qO- http://127.0.0.1:8080/healthz | grep -q ok \
                           && docker exec evexa-fe-smoke wget -qO- http://127.0.0.1:8080/ | grep -qi "<app-root"; then
                            echo "frontend image is healthy and serves the app"
                            exit 0
                        fi
                        sleep 2
                    done
                    docker logs evexa-fe-smoke
                    exit 1
                '''
            }
            post {
                always {
                    sh 'docker rm -f evexa-fe-smoke || true'
                }
            }
        }

        stage('Image security scan') {
            options {
                timeout(time: 25, unit: 'MINUTES')
            }
            steps {
                // Reports fixable HIGH and CRITICAL vulnerabilities. Accepted, time-limited exceptions
                // are listed in .trivyignore (each one has an expiry date). A finding that is not on that
                // list marks the build UNSTABLE (yellow). The trivy-cache volume keeps the databases.
                catchError(buildResult: 'SUCCESS', stageResult: 'UNSTABLE') {
                    sh '''
                        status=0
                        for img in ${IMAGE_NAME} ${FRONTEND_IMAGE}; do
                            cid=$(docker create \
                                -v /var/run/docker.sock:/var/run/docker.sock \
                                -v trivy-cache:/root/.cache/ \
                                ${TRIVY_IMAGE} image --scanners vuln \
                                --severity HIGH,CRITICAL --ignore-unfixed --no-progress \
                                --timeout 20m --exit-code 1 --skip-java-db-update \
                                --ignorefile /.trivyignore $img:${BUILD_NUMBER})
                            docker cp .trivyignore $cid:/.trivyignore
                            docker start -a $cid || status=1
                            docker rm $cid > /dev/null
                        done
                        exit $status
                    '''
                }
            }
        }

        stage('Push images to ECR') {
            steps {
                withCredentials([usernamePassword(credentialsId: 'aws-evexa-deployer',
                                                  usernameVariable: 'AWS_ACCESS_KEY_ID',
                                                  passwordVariable: 'AWS_SECRET_ACCESS_KEY')]) {
                    sh '''#!/bin/bash
                        set -euo pipefail
                        . ci/aws-cli.sh

                        TAG=$(git rev-parse --short=7 HEAD)
                        echo "Image tag for this commit: $TAG"

                        # Use a private Docker config folder so the ECR login is not kept on the laptop.
                        export DOCKER_CONFIG="$WORKSPACE/.docker-ecr"
                        mkdir -p "$DOCKER_CONFIG"
                        trap 'rm -rf "$DOCKER_CONFIG"' EXIT

                        aws ecr get-login-password | docker login --username AWS --password-stdin "$ECR_REGISTRY"

                        for name in "$IMAGE_NAME" "$FRONTEND_IMAGE"; do
                            if aws ecr describe-images --repository-name "$name" --image-ids imageTag="$TAG" >/dev/null 2>&1; then
                                echo "$name:$TAG already exists in ECR (tags are immutable), skipping the push"
                            else
                                docker tag "$name:$BUILD_NUMBER" "$ECR_REGISTRY/$name:$TAG"
                                for attempt in 1 2 3 4; do
                                    if docker push "$ECR_REGISTRY/$name:$TAG"; then break; fi
                                    if [ "$attempt" = "4" ]; then echo "Push failed 4 times"; exit 1; fi
                                    echo "Push failed (attempt $attempt of 4), retrying in 20 seconds"
                                    sleep 20
                                done
                            fi
                        done
                    '''
                }
            }
        }

        stage('Deploy to AWS') {
            steps {
                withCredentials([usernamePassword(credentialsId: 'aws-evexa-deployer',
                                                  usernameVariable: 'AWS_ACCESS_KEY_ID',
                                                  passwordVariable: 'AWS_SECRET_ACCESS_KEY')]) {
                    sh '''#!/bin/bash
                        set -euo pipefail
                        . ci/aws-cli.sh

                        TAG=$(git rev-parse --short=7 HEAD)

                        INSTANCE_ID=$(aws ec2 describe-instances \
                            --filters "Name=tag:Name,Values=evexa-demo-web" "Name=instance-state-name,Values=running" \
                            --query "Reservations[].Instances[].InstanceId" --output text)

                        if [ -z "$INSTANCE_ID" ] || [ "$INSTANCE_ID" = "None" ]; then
                            echo "No running evexa-demo-web server found. The AWS environment is not provisioned, so the deploy is skipped."
                            exit 0
                        fi
                        echo "Deploying $TAG to $INSTANCE_ID"

                        PARAMS="{\\"commands\\":[\\"export HOME=/root; /opt/evexa/deploy.sh ${TAG}\\"]}"
                        COMMAND_ID=$(aws ssm send-command \
                            --instance-ids "$INSTANCE_ID" \
                            --document-name AWS-RunShellScript \
                            --comment "evexa deploy $TAG (Jenkins build $BUILD_NUMBER)" \
                            --timeout-seconds 900 \
                            --parameters "$PARAMS" \
                            --query Command.CommandId --output text)
                        echo "SSM command id: $COMMAND_ID"

                        STATUS=Pending
                        for i in $(seq 1 90); do
                            STATUS=$(aws ssm get-command-invocation --command-id "$COMMAND_ID" --instance-id "$INSTANCE_ID" \
                                --query Status --output text 2>/dev/null || echo Pending)
                            case "$STATUS" in
                                Success|Failed|Cancelled|TimedOut) break ;;
                            esac
                            sleep 10
                        done

                        echo "----- output from the server (last 40 lines) -----"
                        aws ssm get-command-invocation --command-id "$COMMAND_ID" --instance-id "$INSTANCE_ID" \
                            --query StandardOutputContent --output text | tail -40
                        echo "----- errors from the server -----"
                        aws ssm get-command-invocation --command-id "$COMMAND_ID" --instance-id "$INSTANCE_ID" \
                            --query StandardErrorContent --output text | tail -15 || true

                        if [ "$STATUS" != "Success" ]; then
                            echo "Deploy finished with status $STATUS. If the new version was unhealthy, the server rolled back to the previous one."
                            exit 1
                        fi

                        # Public smoke test through the real HTTPS address.
                        IP=$(aws ec2 describe-instances --instance-ids "$INSTANCE_ID" \
                            --query "Reservations[0].Instances[0].PublicIpAddress" --output text)
                        HOST="$(echo "$IP" | tr . -).sslip.io"
                        echo "Smoke testing https://$HOST"
                        curl -fsS --retry 6 --retry-delay 5 --retry-connrefused "https://$HOST/healthz" | grep -q ok
                        curl -fsS "https://$HOST/" | grep -qi "<app-root"
                        echo "Deployed $TAG and the public site answers correctly."
                    '''
                }
            }
        }
    }

    post {
        success {
            echo "Build ${env.BUILD_NUMBER} passed: images ${env.IMAGE_NAME}:${env.BUILD_NUMBER} and ${env.FRONTEND_IMAGE}:${env.BUILD_NUMBER} were built, tested, scanned, pushed and deployed."
        }
        failure {
            echo "Build ${env.BUILD_NUMBER} failed. Open Console Output and read the first ERROR."
        }
    }
}