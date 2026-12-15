// Khabar CI: services (unit, service and integration tests), web app, and a
// source scan. Uses the shared library:
// https://github.com/swarnimsrijan/devops-jenkins-shared-library
//
// Agent needs: JDK 21, Docker (Testcontainers, the web stage's node image) and
// Trivy. See ci/README.md.
@Library('jenkins-shared-library') _

pipeline {
    agent any
    options {
        timestamps()
        timeout(time: 45, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '20'))
        disableConcurrentBuilds()
    }
    environment {
        // Testcontainers: clean up containers even if the build is killed.
        TESTCONTAINERS_RYUK_DISABLED = 'false'
    }
    stages {
        stage('Services: test') {
            steps {
                // Unit and service tests for every module, then all services
                // started together from their boot jars.
                gradle_build(dir: 'services', tasks: 'test integrationTest bootJar', junit: false,
                        archive: '*/build/libs/*.jar')
            }
            post {
                always {
                    junit testResults: 'services/**/build/test-results/**/*.xml', allowEmptyResults: true
                    archiveArtifacts artifacts: 'services/integration-tests/build/service-logs/*.log',
                            allowEmptyArchive: true
                }
            }
        }
        stage('Web') {
            when { expression { fileExists('apps/web/package.json') } }
            agent {
                docker {
                    image 'node:24-alpine'
                    reuseNode true
                }
            }
            steps {
                node_ci(dir: 'apps/web', scripts: ['lint', 'test:unit', 'build'], archive: 'dist/**')
            }
        }
        stage('Source scan') {
            steps {
                // Dependencies and config of the whole repo; fail on critical findings.
                trivy_scan_image(type: 'fs', target: '.', failOn: 'CRITICAL')
            }
        }
    }
    post {
        always {
            generate_reports(projectName: 'khabar', imageName: '', imageTag: '')
            clean_ws()
        }
    }
}
