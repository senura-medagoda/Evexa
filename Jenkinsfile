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
                    sh 'docker build -t ${IMAGE_NAME}:${BUILD_NUMBER} -t ${IMAGE_NAME}:latest .'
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
                                --timeout 20m --exit-code 1 \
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
    }

    post {
        success {
            echo "Build ${env.BUILD_NUMBER} passed: images ${env.IMAGE_NAME}:${env.BUILD_NUMBER} and ${env.FRONTEND_IMAGE}:${env.BUILD_NUMBER} are ready."
        }
        failure {
            echo "Build ${env.BUILD_NUMBER} failed. Open Console Output and read the first ERROR."
        }
    }
}