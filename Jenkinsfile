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
    }

    post {
        success {
            echo "Build ${env.BUILD_NUMBER} passed: image ${env.IMAGE_NAME}:${env.BUILD_NUMBER} is ready."
        }
        failure {
            echo "Build ${env.BUILD_NUMBER} failed. Open Console Output and read the first ERROR."
        }
    }
}