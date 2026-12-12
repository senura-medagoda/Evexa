# Evexa: event ticketing and seat reservation

Evexa lets organizers publish events, customers pick exact seats and pay online, and venue staff check tickets in by scanning QR codes. It is a full-stack application deployed on AWS with infrastructure as code and an automated delivery pipeline.

**Live demo:** <<https://35-154-19-191.sslip.io/>>
(The AWS environment is created for demonstrations and destroyed afterwards to save cost. See [Cost](#cost).)

![Evexa home page](docs/images/home.png)

## Contents

[Features](#features) · [Tech stack](#tech-stack) · [Screenshots](#screenshots) · [Run it locally](#run-it-locally) · [Configuration](#configuration) · [Testing](#testing) · [AWS architecture](#aws-architecture) · [CI/CD pipeline](#cicd-pipeline) · [Security](#security-measures) · [Tested scenarios](#tested-scenarios) · [Runbook](#runbook) · [Cost](#cost) · [Limitations](#known-limitations-and-next-steps) · [Repository map](#repository-map)

## Features

| Role | What they can do |
|---|---|
| **Customer** | Browse and search events, choose exact seats on a seat map, hold them while checking out, pay through PayHere, and receive a QR-code ticket |
| **Organizer** | Create and manage their own events and publish them |
| **Staff** | Scan ticket QR codes with a phone camera. Each ticket is accepted once, and a second scan is rejected |
| **Admin** | Manage user accounts and roles |

Behind the screens:
- JWT authentication with role-based access control (customer, organizer, staff, admin).
- Seats are held for a customer during checkout and released if payment is abandoned, so two people can't buy the same seat.
- Payments use PayHere. The booking is confirmed by PayHere's server-to-server notification, not by the browser returning, and the notification is verified with a signature check.
- Database schema changes are versioned with Flyway.

## Tech stack

| Area | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4, Spring Security (JWT), Flyway, MySQL |
| Frontend | Angular 22 (standalone components, signals, lazy routes), Tailwind CSS 4 |
| Payments | PayHere (sandbox) |
| Containers | Docker multi-stage builds, nginx (non-root), Docker Compose |
| CI/CD | Jenkins, Trivy, Amazon ECR, AWS Systems Manager |
| Cloud | AWS: VPC, EC2, RDS, ECR, SSM Parameter Store, CloudWatch, SNS, IAM |
| Infrastructure as code | Terraform with an S3 remote backend |
| Testing | JUnit and Testcontainers (backend), Vitest (frontend) |

```mermaid
flowchart LR
  Browser["Browser"] --> Nginx["nginx<br/>serves Angular, proxies /api"]
  Nginx --> API["Spring Boot REST API"]
  API --> DB[("MySQL")]
  PayHere["PayHere"] -->|"server-to-server notify"| API
  API -.->|"signed checkout request"| PayHere
```

## Screenshots

| Browse events | Pick seats |
|---|---|
| ![Event list](docs/images/home.png) | ![Seat picker](docs/images/event-detail.png) |

| Customer ticket with QR code | Staff scanner |
|---|---|
| ![Ticket](docs/images/ticket-qr.png) | ![Scanner](docs/images/staff-scanner.png) |

| Organizer | Admin | Mobile |
|---|---|---|
| ![Organizer](docs/images/organizer.png) | ![Admin](docs/images/admin-users.png) | ![Mobile](docs/images/mobile.png) |

## Run it locally

You need Docker Desktop. The Compose file reads `MYSQL_DATABASE`, `MYSQL_USER` and `MYSQL_PASSWORD` from a `.env` file in the repository root. <<CHECK: add a `.env.example` if you have one and mention it here>>

```
# the whole system (database + backend + frontend)
docker compose --profile app up --build
```

Then open `http://localhost:3000`. The API listens on `http://localhost:8080`.

For development, run only the database in Docker and the apps on your machine:
```
docker compose up -d mysql
cd backend  && ./mvnw spring-boot:run        # use the dev profile
cd frontend && npm install && npm start       # http://localhost:4200
```

PayHere must be able to call your machine to confirm payments, so locally you need a public tunnel (for example an ngrok static domain) and the sandbox merchant credentials in your environment.

## Configuration

The `prod` profile has **no default values** for secrets, so the application refuses to start unless they are provided.

| Variable | Purpose |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` in production |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | MySQL connection |
| `JWT_SECRET` | Token signing key |
| `CORS_ALLOWED_ORIGINS` | Allowed browser origins |
| `EVEXA_BOOTSTRAP_ADMIN_ENABLED`, `_EMAIL`, `_PASSWORD`, `_FULL_NAME` | Creates the first admin at startup |
| `EVEXA_PAYHERE_MERCHANT_ID`, `_MERCHANT_SECRET` | PayHere credentials |
| `EVEXA_PAYHERE_RETURN_URL`, `_CANCEL_URL`, `_NOTIFY_URL` | PayHere redirect and callback URLs |

On AWS none of these are stored in files. See [Security](#security-measures).

## Testing

```
cd backend  && ./mvnw verify          # 124 tests: unit and integration (Testcontainers) with coverage
cd frontend && npm test               # 24 tests (Vitest)
```

Both suites run in CI on every commit. The frontend tests run inside the Docker build, so a failing test also stops the image from being built.

---

# Deployment on AWS

![The deployed site over HTTPS](docs/images/site.png)

## What this demonstrates

- Everything is code. Two Terraform layers create every AWS resource: 9 in a permanent foundation layer and 46 in a destroyable environment layer.
- A commit to `main` is tested, built, scanned, pushed to ECR and deployed with no manual step. A bad release rolls itself back.
- There is no SSH and no open database. The server is managed through AWS Systems Manager, and secrets never appear in code, images or logs.
- Recovery was tested, not assumed: rollback, snapshot restore, alarm delivery and a full server replacement.

## AWS architecture

```mermaid
flowchart LR
  User["Customer / PayHere webhook"] -->|"HTTPS 443"| EIP["Elastic IP + sslip.io hostname"]

  subgraph AWS["AWS ap-south-1 (Mumbai)"]
    subgraph VPC["VPC 10.0.0.0/16"]
      subgraph Public["Public subnet 10.0.0.0/24"]
        EC2["EC2 t3.small, Amazon Linux 2023<br/>Caddy (auto HTTPS) - nginx + Angular - Spring Boot"]
      end
      subgraph Private["Two private subnets (no internet route)"]
        RDS[("RDS MySQL 8.4<br/>encrypted, TLS required")]
      end
    end
    ECR[("ECR<br/>immutable tags, scan on push")]
    SSM["Parameter Store<br/>SecureString secrets"]
    CW["CloudWatch alarms"] --> SNS["SNS"] --> Mail["E-mail"]
  end

  EIP --> EC2
  EC2 -->|"3306, only from the web security group"| RDS
  EC2 -.->|"pull images (IAM role)"| ECR
  EC2 -.->|"read settings (IAM role)"| SSM
```

| Layer | Choice | Why |
|---|---|---|
| Network | One VPC, one public subnet, two private subnets, no NAT gateway | The database has no internet route at all. Skipping NAT saves about $1/day. |
| Compute | One EC2 instance running Docker Compose | Simple, cheap and easy to explain. See [Limitations](#known-limitations-and-next-steps). |
| Database | RDS MySQL 8.4 in private subnets, encrypted, single AZ | Managed backups and patching. Reachable only from the web security group. |
| HTTPS | Caddy with automatic Let's Encrypt certificates on a free `sslip.io` hostname | No load balancer or domain cost, and PayHere gets a public HTTPS callback URL. |
| Secrets | Generated by Terraform, stored in SSM Parameter Store as SecureString | Never typed by a person, never in git or in an image. |
| Access | SSM Session Manager and Run Command, no SSH port | No keys to leak and no port 22 to attack. |

## CI/CD pipeline

```mermaid
flowchart LR
  Push["git push to main"] --> Jenkins["Jenkins"]
  Jenkins --> Test["Tests<br/>124 backend, 24 frontend"]
  Test --> Build["Build 2 Docker images"]
  Build --> Scan["Trivy scan<br/>HIGH and CRITICAL"]
  Scan --> Ecr["Push to ECR<br/>tag = git commit id"]
  Ecr --> Deploy["SSM Run Command<br/>deploy.sh tag"]
  Deploy --> Health{"Both containers<br/>healthy?"}
  Health -->|yes| Smoke["HTTPS smoke test"]
  Health -->|no| Rollback["Automatic rollback<br/>to previous tag"]
```

![Jenkins stage view](docs/images/jenkins-stages.png)

- **Tags are commit ids and immutable.** Every running container maps to an exact commit, and rolling back means redeploying an earlier tag.
- **The scan is a quality gate.** A HIGH or CRITICAL finding with an available fix marks the stage yellow. Accepted exceptions live in `.trivyignore`, and each has an expiry date and a written reason. Final state: backend app 0 findings, frontend 0.
- **Jenkins has its own least-privilege AWS user.** It can push to two ECR repositories and run one SSM document on the web server, and nothing else. The access key was created outside Terraform, so it is not in the state file.
- **The build takes about 56 minutes** on a laptop running Docker Desktop. Most of it is Testcontainers-based integration tests and the image scans.

## Security measures

| Area | Measure |
|---|---|
| Network | Only ports 80 and 443 are open. The database accepts connections only from the web security group. No SSH. |
| Server | IMDSv2 enforced. Encrypted EBS volume. Managed through SSM only. |
| Database | Private subnets, encrypted at rest, TLS required (`sslMode=REQUIRED`). |
| Secrets | `random_password` into SecureString. The server reads only the `/evexa/demo/*` path. |
| Containers | Non-root users. Backend and database ports not published. OS security updates applied at build time. |
| IAM | The web server role cannot manage RDS (a delete attempt from the server was denied, as intended). The Jenkins user is scoped to two repositories and one instance. |
| Supply chain | ECR tag immutability, scan on push, Trivy in CI with a digest-pinned scanner image. |
| State | S3 bucket with versioning, encryption, public access blocked, TLS-only policy and native state locking. |

| Database is private | Only 80 and 443 are open |
|---|---|
| ![RDS not publicly accessible](docs/images/rds-private.png) | ![Security group rules](docs/images/security-group.png) |

| Secrets are encrypted | Images are scanned on push |
|---|---|
| ![Parameter Store](docs/images/parameters.png) | ![ECR scan](docs/images/ecr-scan.png) |

## Tested scenarios

| Scenario | Result |
|---|---|
| **Bad release.** A backend image that starts but never becomes healthy was deployed on purpose. | Detected after about 2 minutes, previous version restored automatically in about 45 seconds. Total outage about 3 minutes. Testing it also exposed a bug in my first deploy script (`set -e` ended it before the rollback ran), which I fixed. |
| **Database recovery.** A snapshot was restored into a second private instance. | Snapshot 3.3 minutes, restore 9.3 minutes. Migration history and row counts matched production. The test instance was then deleted. |
| **Server replacement.** The web server was destroyed and recreated by Terraform and redeployed. | About 8 minutes end to end, with no manual file copying. |
| **Full rebuild from nothing.** | <<FILL: minutes, measured in the timed rebuild>> |
| **Alerting.** An alarm was forced into the ALARM state. | The e-mail arrived within a minute. |

![Rollback output](docs/images/rollback.png)
![Alarm e-mail](docs/images/alarm-email.png)

## Runbook

**Create the environment**
```
cd infra/envs/demo
terraform init
terraform apply
```
Then: create the Jenkins deploy user's access key (IAM console) and store it in Jenkins as `aws-evexa-deployer`; put the PayHere keys into Parameter Store:
```
aws ssm put-parameter --name /evexa/demo/PAYHERE_MERCHANT_ID --type SecureString --value '...' --overwrite
aws ssm put-parameter --name /evexa/demo/PAYHERE_MERCHANT_SECRET --type SecureString --value '...' --overwrite
```
Approve the new hostname in the PayHere sandbox, then run a Jenkins build (or `sudo /opt/evexa/deploy.sh <tag>` in a Session Manager shell).

**Deploy or roll back to a specific version**: open a Session Manager shell and run `sudo /opt/evexa/deploy.sh <tag>`.

**Look at logs**: `cd /opt/evexa && docker compose logs --tail 100 backend`.

**Refresh the Trivy Java database** (about monthly): `docker run --rm -v trivy-cache:/root/.cache/ <trivy image> image --download-java-db-only --timeout 60m`.

**Tear down the environment**: `terraform destroy` in `infra/envs/demo`. The state bucket and ECR repositories are kept.

## Cost

The environment is built for demonstrations. The estimated running cost is about **$1.2 per day** (EC2, RDS, public IP). Measured spend for the build and test period: <<FILL: from Billing, Cost Explorer>>. Cost-saving decisions: no NAT gateway, no load balancer, a single small database, one free hostname, and a destroyable environment layer.

## Known limitations and next steps

- **Single server, single AZ.** A production version would use an Auto Scaling group behind an Application Load Balancer and a Multi-AZ database.
- **Deploys cause a short outage** (about 2 to 3 minutes in the failure case) because new containers replace old ones. Blue/green or rolling deploys would remove that.
- **Jenkins runs on a laptop** and polls Git. A hosted CI server with a webhook would be faster and always on.
- **A finding doesn't block the deploy.** A scan finding makes the build yellow rather than failing it. Failing closed is the next hardening step.
- **A free `sslip.io` name** instead of an owned domain with Route 53.
- **Not done yet:** an approval step before organizer events go live, admin event management, the refund flow (needs PayHere business credentials) and image upload (posters are a URL field for now).

## Repository map

| Path | Purpose |
|---|---|
| `backend/` | Spring Boot API, Flyway migrations, tests, Dockerfile |
| `frontend/` | Angular application, nginx config, Dockerfile |
| `docker-compose.yml` | Local development stack |
| `deploy/` | Production Compose file, Caddyfile and `deploy.sh` (copied onto the server at first boot) |
| `infra/bootstrap/` | Permanent foundation: Terraform state bucket and the two ECR repositories |
| `infra/envs/demo/` | Destroyable environment: network, security groups, IAM, RDS, EC2, secrets, monitoring, CI user |
| `Jenkinsfile`, `ci/` | Pipeline definition and helpers |
| `.trivyignore` | Time-limited, justified security exceptions |

---

Built by **Senura Medagoda** · [senuramedagoda.me](https://senuramedagoda.me)