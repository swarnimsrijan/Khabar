# CI (Jenkins)

The root `Jenkinsfile` uses the shared library
[`devops-jenkins-shared-library`](https://github.com/swarnimsrijan/devops-jenkins-shared-library)
(steps `gradle_build`, `node_ci`, `trivy_scan_image`, `generate_reports`, `clean_ws`).

## Stages

| Stage | What | Fails on |
|---|---|---|
| Services: test | `./gradlew test integrationTest bootJar` in `services/`; JUnit for every module; service logs from the integration run are archived | any failing test |
| Web | `npm ci`, lint, Vitest, type-check and build in `apps/web`, inside `node:24-alpine` (skipped until the web app exists) | lint, test, type or build errors |
| Source scan | `trivy fs .` with an archived report | CRITICAL vulnerabilities |

Container image build, scan and push stages are added with the service Dockerfiles.

## Jenkins setup

- **Global pipeline library** (Manage Jenkins → System → Global Trusted Pipeline Libraries):
  name `jenkins-shared-library`, default version `main`, source
  `https://github.com/swarnimsrijan/devops-jenkins-shared-library.git`.
- **Agent**: JDK 21 (or a toolchain-capable JDK), Docker (Testcontainers starts Postgres and
  Valkey; the web stage runs in a Node container), Trivy.
- **Plugins**: Pipeline, Git, Docker Pipeline, JUnit, Timestamper, Workspace Cleanup.
- **Job**: Multibranch Pipeline on `https://github.com/swarnimsrijan/Khabar.git`, script path
  `Jenkinsfile`, so every PR branch gets a build.
- No credentials are needed yet: tests generate their own random secrets.
